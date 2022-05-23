package org.opentcs.adapter.example.netty.telegram.response;

import com.google.common.primitives.Bytes;
import org.opentcs.adapter.utils.AdapterUtils;
import org.opentcs.drivers.vehicle.VehicleCommAdapter;
import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class VehiclePositionResponse extends Response {
    private static final Logger LOG = LoggerFactory.getLogger(VehiclePositionResponse.class);
    private final boolean correct;
    private final double lng;
    private final double lat;

    public VehiclePositionResponse(byte[] telegramData) {
        super(telegramData);
        correct = (rawContent.length == ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH)
                && (rawContent[0] == 'e');
        List<Byte> byteList = Bytes.asList(rawContent);
        lat = AdapterUtils.byteArrayToDouble(Bytes.toArray(byteList.subList(2, 10)));
        lng = AdapterUtils.byteArrayToDouble(Bytes.toArray(byteList.subList(10, 18)));
        //LOG.info("rawContent is {}\n GPS info: correct = {}, lng = {}, lat = {}", rawContent, correct, lng, lat);
    }

    public double getLng() {
        return lng;
    }

    public double getLat() {
        return lat;
    }

    @Override
    public void handle(VehicleCommAdapter vehicleCommAdapter) {

    }

    @Override
    public boolean requestEquals(Request request) {
        return false;
    }

    @Override
    public boolean isCorrectResponse() {
        return correct;
    }
}
