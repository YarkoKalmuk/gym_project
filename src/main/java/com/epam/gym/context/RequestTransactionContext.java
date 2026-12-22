package com.epam.gym.context;

public final class RequestTransactionContext {
    private static final ThreadLocal<String> TRANSACTION_ID = new ThreadLocal<>();

    private RequestTransactionContext() {
    }

    public static void set(String transactionId) {
        TRANSACTION_ID.set(transactionId);
    }

    public static String get() {
        return TRANSACTION_ID.get();
    }

    public static void clear() {
        TRANSACTION_ID.remove();
    }
}
