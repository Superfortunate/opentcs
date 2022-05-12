package org.opentcs.adapter.example.netty.handler;

import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageCodec;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.network.telegram.VehicleAuthRequest;
import org.opentcs.adapter.example.netty.telegram.response.HeartBeatResponse;
import org.opentcs.adapter.example.netty.telegram.response.QueryCurrentOrderResponse;
import org.opentcs.adapter.network.telegram.VehicleAuthResponse;
import org.opentcs.adapter.example.netty.telegram.response.VehiclePositionResponse;
import org.opentcs.adapter.network.VehicleClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.TimeoutException;

public class ExampleEncodeDecodeHandler extends MessageToMessageCodec<Response, Request> {
    private static final Logger LOG = LoggerFactory.getLogger(ExampleEncodeDecodeHandler.class);
    private final String vehicleName;
    private final VehicleClient client;

    public ExampleEncodeDecodeHandler(String vehicleName, VehicleClient client) {
        super();
        this.vehicleName = vehicleName;
        this.client = client;
    }

    @Override
    protected void encode(ChannelHandlerContext ctx, Request msg, List<Object> out) throws Exception {
        LOG.debug("vehicle {} send telegram {} in ExampleEncodeDecodeHandler",
                vehicleName,
                msg.getRawContent());
        out.add(Unpooled.wrappedBuffer(msg.getRawContent()));
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, Response msg, List<Object> out) throws Exception {
        LOG.debug("vehicle {} receive telegram {} in ExampleEncodeDecodeHandler",
                vehicleName,
                msg.getRawContent());
        if (client.getConnected()) {
            client.writeLock();
            if ((msg instanceof HeartBeatResponse)
                    || (msg instanceof VehiclePositionResponse)
                    || (msg instanceof QueryCurrentOrderResponse)) {
                client.getListener().receivedResponse(msg);
            } else if (msg instanceof VehicleAuthResponse) {
                ctx.writeAndFlush(new VehicleAuthRequest(true, true, false));
            } else if (client.getPromise() != null) {
                if (!client.getPromise().isDone() && !client.getPromise().isCancelled()) {
                    client.getPromise().setSuccess(msg);
                }
                client.setPromise(null);
            } else {
                LOG.warn("vehicle {} receive an unexpect response in ExampleEncodeDecodeHandler", vehicleName);
            }
            client.writeUnlock();
        } else {
            LOG.error("vehicle {} might be disconnect in ExampleEncodeDecodeHandler", vehicleName);
        }
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (client.getConnected()) {
            IdleState state = ((IdleStateEvent) evt).state();
            client.writeLock();
            if (IdleState.READER_IDLE.equals(state)) {
                client.setPromise(null);
                client.setConnected(false);
                client.getChannel().close();
                client.setChannel(null);
                client.getListener().onDisconnect();
            } else if (IdleState.WRITER_IDLE.equals(state)) {
                if (client.getPromise() != null) {
                    client.getPromise().setFailure(new TimeoutException("vehicle " + vehicleName + " did not receive the corresponding data within the specified time"));
                    client.setPromise(null);
                }
            }
            client.writeUnlock();
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        cause.printStackTrace();
    }
}
