package com.taskforge.queue;

import java.io.Serial;

public class MalformedTaskMessageException extends RuntimeException {
    @Serial private static final long serialVersionUID = 1L;
    private final String messageId;

    public MalformedTaskMessageException(String messageId, Throwable cause) {
        super("Malformed task message " + messageId, cause);
        this.messageId = messageId;
    }

    public String messageId() { return messageId; }
}
