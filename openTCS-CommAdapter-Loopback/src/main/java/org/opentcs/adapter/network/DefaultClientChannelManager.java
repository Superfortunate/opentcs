package org.opentcs.adapter.network;

import io.netty.bootstrap.Bootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.util.concurrent.Promise;
import org.opentcs.drivers.vehicle.network.ClientChannelManager;
import org.opentcs.drivers.vehicle.network.Request;
import org.opentcs.drivers.vehicle.network.VehicleListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.Objects.requireNonNull;

/**
 * @author jos
 * @date 2022/4/5 22:54:18
 * @description 默认的主动与车辆连接的通信管理类
 */

public class DefaultClientChannelManager implements ClientChannelManager {

    private static final Logger LOG = LoggerFactory.getLogger(DefaultClientChannelManager.class);
    private final VehicleNetworkConfiguration configuration;
    private final ScheduledExecutorService kernelExecutor;
    private final AtomicBoolean initialized;
    private Map<String, VehicleClient> clientMap;
    private Bootstrap bootstrap;
    private ChannelFuture portBindFuture;
    private EventLoopGroup workGroup;

    @Inject
    public DefaultClientChannelManager(VehicleNetworkConfiguration configuration,
                                       @NetworkExecutor ScheduledExecutorService kernelExecutor) {
        LOG.info("DefaultClientChannelManager constructor");
        this.kernelExecutor = requireNonNull(kernelExecutor, "kernelExecutor");
        this.configuration = requireNonNull(configuration, "configuration");
        this.initialized = new AtomicBoolean(false);
        startBootStrap();
    }

    private void startBootStrap() {
        LOG.info("DefaultClientChannelManager start boot strap");
        bootstrap = new Bootstrap();
        workGroup = new NioEventLoopGroup(8, kernelExecutor);
        bootstrap.group(workGroup)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.SO_REUSEADDR, true)
                .option(ChannelOption.TCP_NODELAY, true)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5000)
                .option(ChannelOption.WRITE_BUFFER_WATER_MARK, WriteBufferWaterMark.DEFAULT)
                .localAddress(configuration.clientPort())
                .handler(new ChannelInitializer<NioSocketChannel>() {
                    @Override
                    protected void initChannel(NioSocketChannel ch) throws Exception {
                        ch.pipeline().addLast(new ChannelDuplexHandler());
                    }
                });
        LOG.info("DefaultClientChannelManager start boot strap successfully");
    }

    @Override
    public void initialize() {
        if (initialized.get() || !configuration.clientEnable()) {
            return;
        }

        clientMap = new ConcurrentHashMap<>(16);
        LOG.info("DefaultClientChannelManager initialize finished");
    }

    @Override
    public boolean isInitialized() {
        return initialized.get();
    }

    @Override
    public void terminate() {
        if (!initialized.get() || !configuration.clientEnable()) {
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
            client.writeUnlock();
        });
        this.clientMap.clear();
        LOG.info("DefaultClientChannelManager terminate finished");
    }

    @Override
    public void register(String vehicleName, VehicleListener listener, String ip, Integer port) {
        requireNonNull(vehicleName, "vehicleName");
        requireNonNull(listener, "listener");
        requireNonNull(ip, "vehicleIp");
        requireNonNull(port, "vehiclePort");
        clientMap.put(vehicleName, new VehicleClient(listener, vehicleName, ip, port));
        connect(vehicleName);
    }

    @Override
    public void unregister(String vehicleName) {
        requireNonNull(vehicleName, "vehicleName");
        disconnect(vehicleName);
        clientMap.remove(vehicleName);
    }

    @Override
    public Future<Object> sendTelegram(String vehicleName, Request request) {
        VehicleClient client = clientMap.get(vehicleName);
        if (client != null) {
            client.writeLock();
            try {
                if (client.getChannel() != null && client.getConnected()) {
                    Promise<Object> promise = client.getChannel().eventLoop().newPromise();
                    client.setPromise(promise);
                    client.getChannel().writeAndFlush(request);
                    LOG.debug("vehicle {} send telegram successfully", vehicleName);
                    return promise;
                } else {
                    LOG.error("vehicle {} is on disconnect, and can't send any telegrams", vehicleName);
                    return null;
                }
            } finally {
                client.writeUnlock();
            }
        }
        LOG.error("vehicle {} has not been registered", vehicleName);
        return null;
    }

    @Override
    public void sendTelegramWithoutFuture(String vehicleName, Request request) {
        VehicleClient client = clientMap.get(vehicleName);
        if (client != null) {
            client.readLock();
            if (client.getChannel() != null && client.getConnected()) {
                client.getChannel().writeAndFlush(request);
                LOG.debug("vehicle {} send telegram without promise successfully", vehicleName);
            } else {
                LOG.error("vehicle {} send telegram without promise failed, because of disconnect", vehicleName);
            }
            client.readUnlock();
        }
    }

    @Override
    public void connect(String vehicleName) {
        VehicleClient client = clientMap.get(vehicleName);
        if (client == null || client.getConnected()) {
            return;
        }
        bootstrap.connect(client.getIp(), client.getPort())
                .addListener((ChannelFuture future) -> {
                    if (future.isSuccess()) {
                        LOG.info("vehicle {} connect successfully", vehicleName);
                        client.writeLock();
                        Channel channel = future.channel();
                        List<ChannelHandler> handlerList =
                                (List<ChannelHandler>) client.getListener().getHandlerList(client);
                        for (ChannelHandler handler : handlerList) {
                            channel.pipeline().addLast(handler);
                        }
                        channel.pipeline().removeFirst();
                        client.setChannel(channel);
                        client.setConnected(true);
                        client.setPromise(null);
                        client.getListener().onConnect();
                        client.writeUnlock();
                    } else {
                        LOG.error("vehicle {} connect failure", vehicleName);
                        client.getListener().onDisconnect();
                    }
                });
    }

    @Override
    public void disconnect(String vehicleName) {
        VehicleClient client = clientMap.get(vehicleName);
        if (client == null) {
            return;
        }
        client.writeLock();
        if (client.getPromise() != null) {
            client.getChannel().disconnect().addListener(future -> {
                client.setChannel(null);
                client.setPromise(null);
                client.setConnected(false);
                client.getListener().onDisconnect();
            });
        }
        client.writeUnlock();
    }
}
