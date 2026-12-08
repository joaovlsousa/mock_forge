package com.uepb.exceptions;

import org.antlr.v4.runtime.Token;

public class SemanticException extends RuntimeException {
    public SemanticException(String message, Token token) {
        super("Erro Semântico[%d, %d]: %s".formatted(
            token.getLine(), token.getCharPositionInLine(), message
        ));
    }
}
