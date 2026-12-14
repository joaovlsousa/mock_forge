package com.uepb.compiler.front;

import java.util.ArrayList;
import java.util.List;

public class SchemaDefinition {
    public record Field(String name, DataType type) {}

    private final String tableName;
    private final List<Field> fields = new ArrayList<>();

    public SchemaDefinition(String tableName) {
        this.tableName = tableName;
    }

    public void addField(String name, DataType type) {
        fields.add(new Field(name, type));
    }

    public String getTableName() {
        return tableName;
    }

    public List<Field> getFields() {
        return fields;
    }
}