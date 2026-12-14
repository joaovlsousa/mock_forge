package com.uepb.compiler.front;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

public class SymbolTable {
    private final Deque<Map<String, DataType>> scopes = new ArrayDeque<>();
    private final Map<String, SchemaDefinition> schemas = new HashMap<>();

    public SymbolTable() {
        enterScope();
    }

    public void enterScope() {
        scopes.push(new HashMap<>());
    }

    public void exitScope() {
        if (scopes.size() > 1) {
            scopes.pop();
        }
    }

    public boolean isGlobalScope() {
        return scopes.size() == 1;
    }

    public boolean declareVariable(String name, DataType type) {
        Map<String, DataType> currentScope = scopes.peek();

        if (currentScope.containsKey(name) || schemas.containsKey(name)) {
            return false;
        }

        currentScope.put(name, type);
        return true;
    }

    public DataType getVariable(String name) {
        for (Map<String, DataType> scope : scopes) {
            if (scope.containsKey(name)) {
                return scope.get(name);
            }
        }

        return null;
    }

    public boolean declareSchema(String varName, SchemaDefinition schema) {
        if (schemas.containsKey(varName)
            || scopes.peek().containsKey(varName)) {
            return false;
        }

        schemas.put(varName, schema);
        return true;
    }

    public SchemaDefinition getSchema(String varName) {
        return schemas.get(varName);
    }
}