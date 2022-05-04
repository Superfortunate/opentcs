package org.opentcs.adapter.stm32fxx.netty.handler;

import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageCodec;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.opentcs.adapter.network.VehicleClient;
import org.opentcs.adapter.stm32fxx.netty.telegram.response.HeartBeatResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;

public class EncodeDecodeHandler extends MessageToMessageCodec<Response, Request> {
    private static final Logger LOG = LoggerFactory.getLogger(EncodeDecodeHandler.class);
    private final String vehicleName;
    private final VehicleClient client;

    public EncodeDecodeHandler(String vehicleName, VehicleClient client) {
        super();
        this.vehicleName = Objects.requireNonNull(vehicleName, "vehicleName");
        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    protected void encode(ChannelHandlerContext ctx, Request msg, List<Object> out) throws Exception {
        LOG.info("vehicle {} send telegram {}", vehicleName, msg.getRawContent());
        out.add(Unpooled.wrappedBuffer(msg.getRawContent()));
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, Response msg, List<Object> out) throws Exception {
        LOG.info("vehicle {} receive telegram {}", vehicleName, msg.getRawContent());
        if (client != null && client.getConnected()) {
            client.writeLock();
            if (msg instanceof HeartBeatResponse) {
                client.getListener().receivedResponse(msg);
            } else if (client.getPromise() != null) {
                if (!client.getPromise().isDone() && !client.getPromise().isCancelled()) {
                    client.getPromise().setSuccess(msg);
                }
                client.setPromise(null);
            } else {
                LOG.warn("vehicle {} receive an unexpect response", vehicleName);
            }
            client.writeUnlock();
        } else {
            LOG.error("vehicle {} might be disconnect", vehicleName);
        }
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (client != null && client.getConnected()) {
            IdleState state = ((IdleStateEvent) evt).state();
            client.writeLock();
            if (IdleState.READER_IDLE.equals(state)) {
                client.setConnected(false);
                client.getChannel().close();
                client.setChannel(null);
                client.getListener().onDisconnect();
            } else if (IdleState.WRITER_IDLE.equals(state)) {
                if (client.getPromise() != null && !client.getPromise().isDone()) {
                    client.getPromise().setSuccess(0);
                }
                client.setPromise(null);
            }
            client.writeUnlock();
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        cause.printStackTrace();
    }
}
