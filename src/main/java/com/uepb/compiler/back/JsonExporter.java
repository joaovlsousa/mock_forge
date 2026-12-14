package com.uepb.compiler.back;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.uepb.compiler.front.SchemaDefinition;
import com.uepb.compiler.front.SchemaDefinition.Field;

public class JsonExporter implements OutputExporter {
    private final Map<String, List<String>> recordsByTable = new LinkedHashMap<>();

    @Override
    public void registerSchema(SchemaDefinition schema) {
        recordsByTable.putIfAbsent(schema.getTableName(), new ArrayList<>());
    }

    @Override
    public void emitRecord(SchemaDefinition schema, List<Object> values) {
        List<Field> fields = schema.getFields();
        StringBuilder obj = new StringBuilder("    {\n");

        for (int i = 0; i < fields.size(); i++) {
            String key = fields.get(i).name();
            Object val = values.get(i);

            String formattedVal = (val instanceof String s)
                ? "\"" + s.replace("\"", "\\\"") + "\""
                : String.valueOf(val);

            obj.append("      \"").append(key).append("\": ")
                .append(formattedVal);

            if (i < fields.size() - 1) {
                obj.append(",");
            }

            obj.append("\n");
        }

        obj.append("    }");
        recordsByTable.get(schema.getTableName()).add(obj.toString());
    }

    @Override
    public String buildOutput() {
        StringBuilder sb = new StringBuilder("{\n");
        int tableIndex = 0;

        for (var entry : recordsByTable.entrySet()) {
            sb.append("  \"").append(entry.getKey()).append("\": [\n");
            sb.append(String.join(",\n", entry.getValue()));
            sb.append("\n  ]");

            if (++tableIndex < recordsByTable.size()) {
                sb.append(",");
            }

            sb.append("\n");
        }

        sb.append("}\n");
        return sb.toString();
    }
}