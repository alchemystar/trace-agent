package com.trace.agent;

import net.bytebuddy.asm.Advice;

public class MethodAdvice {
    @Advice.OnMethodEnter(suppress = Throwable.class)
    public static Object onEnter(
        @Advice.Origin("#t") String className,
        @Advice.Origin("#m") String methodName,
        @Advice.Origin("#s") String descriptor
    ) {
        return CallTreeCollector.onMethodEnter(className, methodName, descriptor);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class, suppress = Throwable.class)
    public static void onExit(@Advice.Enter Object entered, @Advice.Thrown Throwable throwable) {
        CallTreeCollector.onMethodExit(entered, throwable);
    }
}
