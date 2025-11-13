package org.opentcs.adapter.network;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.FixedLengthFrameDecoder;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import io.netty.handler.timeout.IdleStateHandler;
import io.netty.util.concurrent.Promise;
import org.opentcs.adapter.network.handler.VehicleAuthenticationHandler;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.ServerChannelManager;
import org.opentcs.drivers.vehicle.network.VehicleListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.google.common.util.concurrent.Uninterruptibles.sleepUninterruptibly;
import static java.util.Objects.requireNonNull;

/**
 * @author jos
 * @date 2022/4/5 21:52:15
 * @description 默认的被动与车辆连接的通信管理类
 */

public class DefaultServerChannelManager implements ServerChannelManager {

    private static final Logger LOG = LoggerFactory.getLogger(DefaultServerChannelManager.class);
    private final VehicleNetworkConfiguration configuration;
    private final ScheduledExecutorService kernelExecutor;
    private final AtomicBoolean initialized;
    private Map<String, VehicleClient> clientMap;
    private ServerBootstrap serverBootstrap;
    private EventLoopGroup bossGroup;
    private EventLoopGroup workGroup;

    @Inject
    public DefaultServerChannelManager(VehicleNetworkConfiguration configuration,
                                       @NetworkExecutor ScheduledExecutorService kernelExecutor) {
        LOG.info("DefaultServerChannelManager constructor");
        this.configuration = requireNonNull(configuration, "configuration");
        this.kernelExecutor = requireNonNull(kernelExecutor, "kernelExecutor");
        clientMap = new ConcurrentHashMap<>(16);
        initialized = new AtomicBoolean(false);
        startServerBootStrap();
    }

    private void startServerBootStrap() {
        LOG.info("DefaultServerChannelManager start server boot strap");
        serverBootstrap = new ServerBootstrap();
        bossGroup = new NioEventLoopGroup(1, kernelExecutor);
        workGroup = new NioEventLoopGroup(8, kernelExecutor);
        serverBootstrap.group(bossGroup, workGroup)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, 512)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childOption(ChannelOption.SO_REUSEADDR, true)
                .childOption(ChannelOption.WRITE_BUFFER_WATER_MARK, WriteBufferWaterMark.DEFAULT)
                .childHandler(new ChannelInitializer<NioSocketChannel>() {
                    @Override
                    protected void initChannel(NioSocketChannel ch) throws Exception {
                        ChannelPipeline pipeline = ch.pipeline();
                        pipeline.addLast(new IdleStateHandler(16, 8, 0, TimeUnit.SECONDS));
                        pipeline.addLast(new FixedLengthFrameDecoder(24));
                        // 发送日志
                        pipeline.addLast(new LoggingHandler(LogLevel.INFO));
                        pipeline.addLast(new VehicleAuthenticationHandler(clientMap));
                    }
                });
        try {
            serverBootstrap.bind(configuration.serverPort()).sync();
            LOG.info("server channel manager bind port {} successfully", configuration.serverPort());
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void register(String authKey, String vehicleName, VehicleListener listener) {
        requireNonNull(authKey, "authKey");
        requireNonNull(vehicleName, "vehicleName");
        requireNonNull(listener, "listener");
        if (clientMap.containsKey(authKey)) {
            return;
        }
        clientMap.put(authKey, new VehicleClient(listener, vehicleName));
        LOG.info("vehicle {} with authKey {} register successful in server channel manager", vehicleName, authKey);
    }

    @Override
    public void unregister(String authKey) {
        requireNonNull(authKey, "authKey");
        VehicleClient client = clientMap.remove(authKey);
        if (client == null) {
            return;
        }
        client.writeLock();
        if (client.getPromise() != null) {
            client.getPromise().tryFailure(new RuntimeException("vehicle " + client.getVehicleName() + " is unregister now"));
            client.setPromise(null);
        }
        if (client.getChannel() != null) {
            client.getChannel().close();
            client.setChannel(null);
        }
        client.setConnected(false);
        client.getListener().onDisconnect();
        client.writeUnlock();
        LOG.info("vehicle {} with authKe {} unregisters successfully", client.getVehicleName(), authKey);
    }

    @Override
    public Promise<Object> sendTelegram(String authKey, Request request) {
        requireNonNull(authKey, "authKey");
        VehicleClient client = clientMap.get(authKey);
        if (client != null) {
            client.writeLock();
            try {
                if (client.getChannel() != null && client.getConnected()) {
                    Promise<Object> promise = client.getChannel().eventLoop().newPromise();
                    client.setPromise(promise);
                    client.getChannel().writeAndFlush(request);
                    return promise;
                } else {
                    LOG.error("vehicle {} with authKey {} is on disconnect, and can't send any telegrams", client.getVehicleName(), authKey);
                    return null;
                }
            } finally {
                client.writeUnlock();
            }
        }
        return null;
    }

    @Override
    public void sendDelayTelegramWithoutFuture(String authKey, Request request) {
        sendDelayTelegramWithoutFuture(authKey, request, 50L);
    }

    @Override
    public void sendDelayTelegramWithoutFuture(String authKey, Request request, Long delayTime) {
        for (int i = 1; i <= 3; i ++) { // 连发3次，提升发送成功率
            sleepUninterruptibly(delayTime, TimeUnit.MILLISECONDS);
            sendTelegramWithoutFuture(authKey, request);
        }
    }

    @Override
    public void sendTelegramWithoutFuture(String authKey, Request request) {
        requireNonNull(authKey, "authKey");
        VehicleClient client = clientMap.get(authKey);
        if (client == null) {
            return;
        }
        client.readLock();
        if (client.getConnected()) {
            client.getChannel().writeAndFlush(request);
        }
        client.readUnlock();
    }

    @Override
    public void initialize() {
        if (isInitialized() || !configuration.serverEnable()) {
            return;
        }
        this.clientMap = new ConcurrentHashMap<>(16);
        LOG.info("DefaultServerChannelManager initialize finished");
    }

    @Override
    public boolean isInitialized() {
        return initialized.get();
    }

    @Override
    public void terminate() {
        if (!isInitialized() || !configuration.serverEnable()) {
            return;
        }
        this.clientMap.forEach((key, client) -> {
            client.writeLock();
            if (client.getPromise() != null) {
                client.getPromise().setFailure(new RuntimeException("reload map"));
                client.setPromise(null);
            }
            if (client.getChannel() != null) {
                client.getChannel().closeFuture();
                client.setChannel(null);
            }
            client.setConnected(false);
            client.getListener().onDisconnect();
            client.writeUnlock();
        });
        this.clientMap.clear();
        LOG.info("DefaultServerChannelManager terminate finished");
    }
}
