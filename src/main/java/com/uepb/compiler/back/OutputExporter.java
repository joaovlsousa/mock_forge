package com.uepb.compiler.back;

import java.util.List;

import com.uepb.compiler.front.SchemaDefinition;

public interface OutputExporter {
    void registerSchema(SchemaDefinition schema);

    void emitRecord(SchemaDefinition schema, List<Object> values);

    String buildOutput();
}