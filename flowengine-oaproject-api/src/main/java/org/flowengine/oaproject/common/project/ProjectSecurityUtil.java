package org.flowengine.oaproject.common.project;

public interface ProjectSecurityUtil {

    boolean isRateLimited(String key, int limit, int windowSeconds);

    boolean tryLock(String key, int waitSeconds, int leaseSeconds);

    boolean tryLockNonBlocking(String key, int leaseSeconds);

    void unlock(String key);

    void logOperation(Long userId, String operation, Long targetId, String message);
}
