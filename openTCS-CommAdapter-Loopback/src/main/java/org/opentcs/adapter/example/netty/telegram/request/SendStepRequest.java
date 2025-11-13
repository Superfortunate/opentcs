package org.opentcs.adapter.example.netty.telegram.request;

import org.opentcs.adapter.example.ExampleAdapterConstants;
import org.opentcs.adapter.network.TelegramUtils;
import org.opentcs.data.model.Path;
import org.opentcs.data.model.Point;
import org.opentcs.drivers.vehicle.MovementCommand;
import org.opentcs.drivers.vehicle.network.Request;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SendStepRequest extends Request {
    private static final Logger LOG = LoggerFactory.getLogger(SendStepRequest.class);

    private static final int isResendBit = 1;

    private static final int isObstacleAvoidanceBit = 2;

    private final Point destinationPoint; // 行驶的目标点
    private final int direction; // 行驶的方式。直行或转弯
    private final int id; // 转弯的方式
    private final int radius; // 转弯半径
    private final int distance; // 转弯距离
    private final int speed; // 速度
    private final int throttleControl; // 油门控制
    private final int lidar; // 雷达的参数
    private final int camera; // 相机的参数
    private final int operation; // 操作的参数
    private final boolean isObstacleAvoidance; // 是否绕障
    private boolean isResend; // 是否是重发的

    public SendStepRequest(MovementCommand cmd) {
        this(cmd, 0);
    }

    public SendStepRequest(MovementCommand cmd, int state) {
        super(ExampleAdapterConstants.EXAMPLE_TELEGRAM_LENGTH);
        Path path = cmd.getStep().getPath();
        this.destinationPoint = cmd.getStep().getDestinationPoint();
        int pointName = Integer.parseInt(this.destinationPoint.getName());
        long x = this.destinationPoint.getPosition().getX() / 10;
        long y = this.destinationPoint.getPosition().getY() / 10;
        long absX = Math.abs(x);
        long absY = Math.abs(y);
        this.rawContent[0] = 'n';
        this.rawContent[1] = (byte) ((pointName >> 8) & 0xff);
        this.rawContent[2] = (byte) (pointName & 0xff);
        this.rawContent[3] = (byte) ((x < 0 ? 128 : 0) + ((absX >> 16) & 0x7f));
        this.rawContent[4] = (byte) ((absX >> 8) & 0xff);
        this.rawContent[5] = (byte) (absX & 0xff);
        this.rawContent[6] = (byte) ((y < 0 ? 128 : 0) + ((absY >> 16) & 0x7f));
        this.rawContent[7] = (byte) ((absY >> 8) & 0xff);
        this.rawContent[8] = (byte) (absY & 0xff);
        this.id = TelegramUtils.StringToInt(path.getProperty("id"));
        this.radius = TelegramUtils.StringToInt(path.getProperty("radius"));
        this.distance = TelegramUtils.StringToInt(path.getProperty("distance"));
        this.speed = TelegramUtils.StringToInt(path.getProperty("speed"));
        this.throttleControl = TelegramUtils.StringToInt(path.getProperty("accelerator"));
        this.lidar = TelegramUtils.StringToInt(path.getProperty("lidar"));
        this.camera = TelegramUtils.StringToInt(path.getProperty("camera"));
        this.operation = cmd.isWithoutOperation() ? 0 : 1;
        this.isObstacleAvoidance = (state & isObstacleAvoidanceBit) != 0;
        this.isResend = (state & isResendBit) != 0;
        LOG.info(toString());
        if (ExampleAdapterConstants.EXAMPLE_REVERSE_OPERATION.equals(cmd.getFinalOperation())) {
            this.direction = (this.id == 0 ? 3 : 5);
        } else {
            this.direction = (this.id == 0 ? 1 : 2);
        }
        this.rawContent[10] = (byte) this.direction;
        this.rawContent[11] = (byte) this.id;
        this.rawContent[12] = (byte) this.radius;
        this.rawContent[13] = (byte) this.distance;
        this.rawContent[14] = (byte) this.speed;
        this.rawContent[15] = (byte) this.throttleControl;
        this.rawContent[16] = (byte) this.lidar;
        this.rawContent[17] = (byte) this.camera;
        this.rawContent[18] = (byte) this.operation;
        this.rawContent[19] = (byte) (this.isObstacleAvoidance ? 1 : 0);
        this.rawContent[22] = (byte) (this.isResend ? 1 : 0);
        updateCheckCode();
    }

    public Point getDestinationPoint() {
        return destinationPoint;
    }

    public int getDirection() {
        return direction;
    }

    public int getId() {
        return id;
    }

    public int getRadius() {
        return radius;
    }

    public int getDistance() {
        return distance;
    }

    public int getSpeed() {
        return speed;
    }

    public int getThrottleControl() {
        return throttleControl;
    }

    public int getLidar() {
        return lidar;
    }

    public int getCamera() {
        return camera;
    }

    public boolean getIsResend() {
        return isResend;
    }

    public int getOperation() {
        return operation;
    }

    public void setIsResend(boolean isResend) {
        this.isResend = isResend;
        this.rawContent[22] = (byte) (this.isResend ? 1 : 0);
        updateCheckCode();
    }


    @Override
    public String toString() {
        return "SendStepRequest{" +
                "destinationPoint=" + destinationPoint +
                ", direction=" + direction +
                ", id=" + id +
                ", radius=" + radius +
                ", distance=" + distance +
                ", speed=" + speed +
                ", throttleControl=" + throttleControl +
                ", lidar=" + lidar +
                ", camera=" + camera +
                ", operation=" + operation +
                ", isResend=" + isResend +
                '}';
    }
}
