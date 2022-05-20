package org.opentcs.adapter.network.handler;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.opentcs.adapter.example.netty.handler.ExampleByteToResponseHandler;
import org.opentcs.adapter.example.netty.handler.ExampleEncodeDecodeHandler;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.adapter.network.telegram.VehicleAuthRequest;
import org.opentcs.adapter.network.telegram.VehicleAuthResponse;
import org.opentcs.adapter.network.VehicleClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.TimeUnit;

public class VehicleAuthenticationHandler extends ChannelDuplexHandler {
    private static final Logger LOG = LoggerFactory.getLogger(VehicleAuthenticationHandler.class);
    private final Map<String, VehicleClient> clientMap;
    private int dealNumber;

    public VehicleAuthenticationHandler(Map<String, VehicleClient> clientMap) {
        super();
        this.clientMap = clientMap;
        dealNumber = 0;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        super.channelActive(ctx);
        sendReply(ctx, true, false, false, 50);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        super.channelInactive(ctx);
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (dealNumber >= 10) {
            LOG.info("the channel auth failed more than 10 times and does not deal with any receive data");
            return;
        }
        ByteBuf buf = (ByteBuf) msg;
        byte[] receiveData = new byte[24];
        buf.readBytes(receiveData);
        LOG.debug("receive msg {}", receiveData);
        VehicleAuthResponse resp = new VehicleAuthResponse(receiveData);
        if (resp.isCorrectResponse()) {
            String authKey = resp.getAuthKey();
            if (clientMap.containsKey(authKey)) {
                // TODO: 发送消息给车辆，告诉它已经连上
                VehicleClient client = clientMap.get(authKey);
                client.writeLock();
                client.setChannel(ctx.channel());
                client.setConnected(true);
                client.getListener().getHandlerList(client).forEach(o -> {
                    ChannelHandler handler = (ChannelHandler) o;
                    ctx.pipeline().addLast(handler);
                });
                ctx.pipeline().remove(this);
                sendReply(ctx, true, true, false, 50);
                client.getListener().onConnect();
                client.writeUnlock();
                return;
            }
        } else {
            LOG.error("remote vehicle does not pass the validation, no other responses will be processed");
        }
        if (++dealNumber >= 10) {
            LOG.debug("receive message from remote vehicle {} more than 10 times but authenticate " +
                    "failed. it will close this channel", ctx.channel().remoteAddress());
            sendReply(ctx, false, false, true, 200);
            ctx.close();
        } else {
            sendReply(ctx, true, false, false, 200);
        }
    }

    @Override
    public void channelReadComplete(ChannelHandlerContext ctx) throws Exception {
        super.channelReadComplete(ctx);
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (msg instanceof Request) {
            ctx.write(Unpooled.wrappedBuffer(((Request) msg).getRawContent()), promise);
        } else {
            ctx.write(msg, promise);
        }
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            IdleState state = ((IdleStateEvent) evt).state();
            if (IdleState.READER_IDLE.equals(state)) {
                LOG.warn("remote vehicle {} did not send any message within limit time and will close it later", ctx.channel().remoteAddress());
                sendReply(ctx, false, false, true, 0);
                ctx.close();
            }
        } else {
            LOG.error("the handler can't process this event trigger");
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        cause.printStackTrace();
        sendReply(ctx, false, false, true, 0);
        ctx.close();
    }

    private void sendReply(ChannelHandlerContext ctx, boolean isCorrect, boolean isAuth, boolean isClose, long timeNumber) {
        if (timeNumber <= 0) {
            ctx.channel().writeAndFlush(new VehicleAuthRequest(isCorrect, isAuth, isClose));
        } else {
            ctx.executor().schedule(() -> ctx.channel().writeAndFlush(new VehicleAuthRequest(isCorrect, isAuth, isClose)), timeNumber, TimeUnit.MILLISECONDS);
        }
    }
}
