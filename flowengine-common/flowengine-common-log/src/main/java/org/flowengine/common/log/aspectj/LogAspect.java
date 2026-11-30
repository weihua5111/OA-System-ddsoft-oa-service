package org.flowengine.common.log.aspectj;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;

/**
 * 鎿嶄綔鏃ュ織璁板綍
 *
 */
public class LogAspect {

    /**
     * Pointcut definition
     */
    @Pointcut("@annotation(org.flowengine.common.log.annotation.Log)")
    public void logPointcut() {
    }

    /**
     * Around advice
     */
    @Around("logPointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        return joinPoint.proceed();
    }

}
