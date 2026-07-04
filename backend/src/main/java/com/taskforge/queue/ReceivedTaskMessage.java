package com.taskforge.queue;

public record ReceivedTaskMessage(String messageId, TaskMessage taskMessage) {}
