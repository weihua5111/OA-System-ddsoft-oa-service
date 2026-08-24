package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImMessageRecallService {

    private static final long RECALL_TIME_LIMIT = 2 * 60 * 1000;

    public boolean isRecallable(Long timestamp) {
        if (timestamp == null) {
            return false;
        }
        long currentTime = System.currentTimeMillis();
        long elapsedTime = currentTime - timestamp;
        return elapsedTime <= RECALL_TIME_LIMIT;
    }
}
