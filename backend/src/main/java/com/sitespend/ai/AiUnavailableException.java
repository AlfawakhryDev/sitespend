package com.sitespend.ai;

/** AI is switched off, over budget or failing. Callers degrade gracefully; the core app keeps working. */
public class AiUnavailableException extends RuntimeException {

    public AiUnavailableException(String message) {
        super(message);
    }
}
