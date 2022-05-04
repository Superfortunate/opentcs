package org.opentcs.adapter.example.netty.handler;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import org.opentcs.adapter.network.VehicleClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public class VehicleDistributeHandler extends ChannelInboundHandlerAdapter {
    private static final Logger LOG = LoggerFactory.getLogger(VehicleDistributeHandler.class);
    private final Map<String, VehicleClient> clientMap;

    public VehicleDistributeHandler(Map<String, VehicleClient> clientMap) {
        this.clientMap = clientMap;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        for (VehicleClient client: clientMap.values()) {
            if (client.getChannel() == null) {
                client.writeLock();
                String vehicleName = client.getVehicleName();
                LOG.info("vehicle {} is distribute", vehicleName);
                client.setChannel(ctx.channel());
                client.setConnected(true);
                ctx.pipeline().addLast(new ExampleByteToResponseHandler(vehicleName));
                ctx.pipeline().addLast(new ExampleEncodeDecodeHandler(vehicleName, client));;
                ctx.pipeline().remove(this);
                client.getListener().onConnect();
                client.writeUnlock();
                return;
            }
        }
        ctx.close();
    }
}
