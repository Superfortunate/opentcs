package org.opentcs.adapter.network;

import io.netty.channel.Channel;
import io.netty.util.concurrent.Promise;
import org.opentcs.drivers.vehicle.network.VehicleListener;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class VehicleClient {
    private String vehicleName;
    private String ip;
    private final int port;
    private final VehicleListener listener;
    private final AtomicBoolean connected;
    private final ReentrantReadWriteLock lock;
    private volatile Channel channel;
    private volatile Promise<Object> promise;

    public VehicleClient(VehicleListener listener, String vehicleName) {
        this(listener, vehicleName, "127.0.0.1", 3344);
    }

    public VehicleClient(VehicleListener listener, String vehicleName, String ip, int port) {
        this.listener = listener;
        this.vehicleName = vehicleName;
        this.ip = ip;
        this.port = port;
        this.connected = new AtomicBoolean(false);
        this.lock = new ReentrantReadWriteLock(true);
    }

    public String getVehicleName() {
        return vehicleName;
    }

    public String getIp() {
        return ip;
    }

    public int getPort() {
        return port;
    }

    public VehicleListener getListener() {
        return listener;
    }

    public boolean getConnected() {
        return connected.get();
    }

    public Channel getChannel() {
        return channel;
    }

    public Promise<Object> getPromise() {
        return promise;
    }

    public void setChannel(Channel channel) {
        this.channel = channel;
    }

    public void setPromise(Promise<Object> promise) {
        this.promise = promise;
    }

    public void setConnected(boolean connected) {
        this.connected.set(connected);
    }

    public boolean tryWriteLock() {
        return this.lock.writeLock().tryLock();
    }

    public boolean tryReadLock() {
        return this.lock.readLock().tryLock();
    }

    public void writeLock() {
        this.lock.writeLock().lock();
    }

    public void readLock() {
        this.lock.readLock().lock();
    }

    public void writeUnlock() {
        this.lock.writeLock().unlock();
    }

    public void readUnlock() {
        this.lock.readLock().unlock();
    }
}
