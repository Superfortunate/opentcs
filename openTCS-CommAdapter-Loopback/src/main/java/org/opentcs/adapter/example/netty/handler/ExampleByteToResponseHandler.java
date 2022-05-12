package org.opentcs.adapter.example.netty.handler;

import com.sun.nio.sctp.IllegalReceiveException;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.adapter.example.netty.telegram.response.*;
import org.opentcs.adapter.network.telegram.VehicleAuthResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class ExampleByteToResponseHandler extends ByteToMessageDecoder {
    private static final Logger LOG = LoggerFactory.getLogger(ExampleByteToResponseHandler.class);
    private final String vehicleName;

    public ExampleByteToResponseHandler(String vehicleName) {
        super();
        this.vehicleName = vehicleName;
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) throws Exception {
        byte[] receiveData = new byte[ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH];
        in.readBytes(receiveData);
        byte responseType = receiveData[0];
        LOG.debug("vehicle {} receive data {} in ExampleByteToResponseHandler",
                vehicleName,
                receiveData);
        if (responseType == 'a') {
            out.add(new HeartBeatResponse(receiveData));
        } else if (responseType == 'c') {
            out.add(new SetVehiclePositionResponse(receiveData));
        } else if (responseType == 'e') {
            out.add(new VehiclePositionResponse(receiveData));
        } else if (responseType == 'f') {
            out.add(new SendFreePointResponse(receiveData));
        } else if (responseType == 'g') {
            out.add(new SendFreePointCheckResponse(receiveData));
        } else if (responseType == 'k') {
            out.add(new QueryCurrentOrderResponse(receiveData));
        } else if (responseType == 'm') {
            out.add(new SendStepCheckResponse(receiveData));
        } else if (responseType == 'n') {
            out.add(new SendStepResponse(receiveData));
        } else if (responseType == 'r') {
            out.add(new WithdrawOrderResponse(receiveData));
        } else if (responseType == 'w') {
            out.add(new VehicleAuthResponse(receiveData));
        } else {
            throw new IllegalReceiveException("receive unknown response");
        }
    }
}
