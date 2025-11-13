package org.opentcs.adapter.common;

import org.opentcs.components.Lifecycle;

import java.io.Serializable;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * @author jos
 * @date 2022/10/9 22:21:14
 * @description 资源点缓存类
 */

public class ResourceCache implements Lifecycle, Serializable {

    private final Set<String> resourceSet = new ConcurrentSkipListSet<>();

    private final ReadWriteLock lock = new ReentrantReadWriteLock(true);

    private boolean initialized = false;

    @Override
    public void initialize() {
        if (isInitialized()) {
            return;
        }
        initialized = true;
    }

    @Override
    public boolean isInitialized() {
        return initialized;
    }

    @Override
    public void terminate() {
        if (!isInitialized()) {
            return;
        }
        initialized = false;
        this.resourceSet.clear();
    }

    public boolean occupyResource(String resourceName) {
        lock.writeLock().lock();
        boolean result = resourceSet.add(resourceName);
        lock.writeLock().unlock();
        return result;
    }

    public boolean releaseResource(String resourceName) {
        lock.writeLock().lock();
        boolean result = resourceSet.remove(resourceName);
        lock.writeLock().unlock();
        return result;
    }

    public void releaseAllResources() {
        lock.writeLock().lock();
        resourceSet.clear();
        lock.writeLock().unlock();
    }

    public boolean contains(String resourceName) {
        lock.readLock().lock();
        boolean result = resourceSet.contains(resourceName);
        lock.readLock().unlock();
        return result;
    }
}
