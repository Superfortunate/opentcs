package org.opentcs.data.cache;

import org.opentcs.components.Lifecycle;
import org.opentcs.data.model.Point;

import javax.annotation.Nonnull;
import java.io.Serializable;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * @author: sun
 * @date: 2022/3/15
 * @time: 上午12:11
 * @description: 存储管控区信息
 */

public class AreaCache implements Lifecycle, Serializable {
    private ReentrantReadWriteLock lock;
    private Map<String, String> pointAreaMap;
    private Map<String, Set<String>> areaPointCollectionMap;

    public AreaCache() {
        this.lock = new ReentrantReadWriteLock(true);
        this.pointAreaMap = new HashMap<>();
        this.areaPointCollectionMap = new HashMap<>();
    }

    @Override
    public void initialize() {

    }

    @Override
    public boolean isInitialized() {
        return true;
    }

    @Override
    public void terminate() {
        this.lock = null;
        this.pointAreaMap.clear();
        this.pointAreaMap = null;
        this.areaPointCollectionMap.clear();
        this.areaPointCollectionMap = null;
    }

    public void reloadAreaInfo(@Nonnull Map<String, List<String>> areaMap) {
        lock.writeLock().lock();
        this.pointAreaMap.clear();
        this.areaPointCollectionMap.clear();
        areaMap.forEach((areaCode, pointNameList) -> {
            Set<String> pointNameSet = new HashSet<>(pointNameList);
            for (String pointName: pointNameSet) {
                this.pointAreaMap.put(pointName, areaCode);
            }
            this.areaPointCollectionMap.put(areaCode, pointNameSet);
        });
        lock.writeLock().unlock();
    }

    public boolean isAreaPoint(Point point) {
        return point != null && isAreaPoint(point.getName());
    }

    public boolean isAreaPoint(String pointName) {
        if (Objects.isNull(pointName)) {
            return false;
        }
        boolean result = false;
        lock.readLock().lock();
        result = this.pointAreaMap.get(pointName) != null;
        lock.readLock().unlock();
        return result;
    }

    public String getAreaCode(Point point) {
        if (point == null) {
            return null;
        }
        return getAreaCode(point.getName());
    }

    public String getAreaCode(String pointName) {
        if (Objects.isNull(pointName)) {
            return null;
        }
        String result = null;
        lock.readLock().lock();
        result = this.pointAreaMap.get(pointName);
        lock.readLock().unlock();
        return result;
    }

    public Set<String> getAreaPoints(String areaCode) {
        if (Objects.isNull(areaCode)) {
            return new HashSet<>();
        }
        lock.readLock().lock();
        try {
            return this.areaPointCollectionMap.get(areaCode);
        }
        finally {
            lock.readLock().unlock();
        }
    }
}
