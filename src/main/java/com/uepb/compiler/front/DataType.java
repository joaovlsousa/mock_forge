package com.uepb.compiler.front;

public enum DataType {
    INT, FLOAT, STRING, BOOL, SCHEMA;

    public static DataType fromString(String type) {
        return switch (type) {
        case "int" -> INT;
        case "float" -> FLOAT;
        case "string" -> STRING;
        case "bool" -> BOOL;
        default -> throw new IllegalArgumentException(
            "Tipo desconhecido: " + type
        );
        };
    }

    public boolean isNumeric() {
        return this == INT || this == FLOAT;
    }
}