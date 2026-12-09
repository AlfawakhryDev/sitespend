package com.sitespend.common;

/** Thrown when a request is valid but breaks a business rule, e.g. approving past the budget. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
