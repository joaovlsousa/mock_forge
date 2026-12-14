package com.uepb.compiler.back;

import java.util.List;
import java.util.stream.Collectors;

import com.uepb.compiler.front.DataType;
import com.uepb.compiler.front.SchemaDefinition;

public class SqlExporter implements OutputExporter {
    private final StringBuilder sb = new StringBuilder();

    @Override
    public void registerSchema(SchemaDefinition schema) {
        sb.append("CREATE TABLE IF NOT EXISTS ").append(schema.getTableName())
            .append(" (\n");

        String cols = schema.getFields().stream()
            .map(f -> "    " + f.name() + " " + mapSqlType(f.type()))
            .collect(Collectors.joining(",\n"));

        sb.append(cols).append("\n);\n\n");
    }

    @Override
    public void emitRecord(SchemaDefinition schema, List<Object> values) {
        String colNames = schema.getFields().stream()
            .map(SchemaDefinition.Field::name)
            .collect(Collectors.joining(", "));

        String formattedValues = values.stream().map(this::formatSqlValue)
            .collect(Collectors.joining(", "));

        sb.append("INSERT INTO ").append(schema.getTableName()).append(" (")
            .append(colNames).append(") VALUES (").append(formattedValues)
            .append(");\n");
    }

    @Override
    public String buildOutput() {
        return sb.toString();
    }

    private String mapSqlType(DataType type) {
        return switch (type) {
        case INT -> "INT";
        case FLOAT -> "FLOAT";
        case STRING -> "VARCHAR(255)";
        case BOOL -> "BOOLEAN";
        default -> "TEXT";
        };
    }

    private String formatSqlValue(Object val) {
        if (val instanceof String s) {
            return "'" + s.replace("'", "''") + "'";
        }

        return String.valueOf(val);
    }
}