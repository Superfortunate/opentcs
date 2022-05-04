package org.opentcs.adapter.stm32fxx.netty.handler;

import com.sun.nio.sctp.IllegalReceiveException;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import org.opentcs.adapter.stm32fxx.STM32FXXAdapterConstants;
import org.opentcs.adapter.stm32fxx.netty.telegram.response.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class ByteToResponseHandler extends ByteToMessageDecoder {
    private static final Logger LOG = LoggerFactory.getLogger(ByteToResponseHandler.class);
    private final String vehicleName;

    public ByteToResponseHandler(String vehicleName) {
        super();
        this.vehicleName = vehicleName;
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) throws Exception {
        byte[] receiveData = new byte[STM32FXXAdapterConstants.STM32FXX_TELEGRAM_LENGTH];
        in.readBytes(receiveData);
        byte responseType1 = receiveData[0];
        byte responseType2 = receiveData[1];
        LOG.debug("vehicle {} receive data {} in ByteToResponseHandler", vehicleName, receiveData);
        if (responseType1 == 65) {
            out.add(new HeartBeatResponse(receiveData));
        } else if (responseType1 == 71 && responseType2 == 1) {
            out.add(new CheckMapInfoResponse(receiveData));
        } else if (responseType1 == 85 && responseType2 == 1) {
            out.add(new SendMapInfoResponse(receiveData));
        } else if (responseType1 == 85 && responseType2 == 2) {
            out.add(new SendMapWallResponse(receiveData));
        } else if (responseType1 == 85 && responseType2 == 3) {
            out.add(new SendMapEndResponse(receiveData));
        } else if (responseType1 == 80)  {
            out.add(new SendNextStepResponse(receiveData));
        } else if (responseType1 == 83 && responseType2 == 1) {
            out.add(new SetVehiclePositionResponse(receiveData));
        } else {
            throw new IllegalReceiveException("receive unknown response");
        }
    }

}
