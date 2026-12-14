package com.uepb.compiler.back;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

import com.uepb.MockForgeBaseVisitor;
import com.uepb.MockForgeParser.*;
import com.uepb.compiler.front.DataType;
import com.uepb.compiler.front.SchemaDefinition;

public class InterpreterVisitor extends MockForgeBaseVisitor<Object> {
    private final Deque<Map<String, Object>> memoryScopes = new ArrayDeque<>();
    private final Map<String, SchemaDefinition> schemas = new HashMap<>();
    private final OutputExporter exporter;

    private static final List<String> FIRST_NAMES = List.of(
        "Ana", "Bruno", "Carla", "Diego", "Elena", "Felipe", "Gabriela", "Lucas"
    );
    private static final List<String> LAST_NAMES = List.of(
        "Silva", "Souza", "Lima", "Costa", "Pereira", "Almeida", "Ferreira"
    );
    private static final List<String> DOMAINS = List
        .of("gmail.com", "outlook.com", "empresa.com.br", "tech.io");

    public InterpreterVisitor(OutputExporter exporter) {
        this.exporter = exporter;
        memoryScopes.push(new HashMap<>());
    }

    private void setVariable(String name, Object value) {
        for (Map<String, Object> scope : memoryScopes) {
            if (scope.containsKey(name)) {
                scope.put(name, value);
                return;
            }
        }

        memoryScopes.peek().put(name, value);
    }

    private Object getVariable(String name) {
        for (Map<String, Object> scope : memoryScopes) {
            if (scope.containsKey(name)) {
                return scope.get(name);
            }
        }

        return null;
    }

    @Override
    public Object visitSchemaDecl(SchemaDeclContext ctx) {
        String varName = ctx.ID().getText();
        String rawTable = ctx.STRING().getText();
        String tableName = rawTable.substring(1, rawTable.length() - 1);
        SchemaDefinition schema = new SchemaDefinition(tableName);

        for (FieldDefContext fieldCtx : ctx.fieldDef()) {
            schema.addField(
                fieldCtx.ID().getText(),
                DataType.fromString(fieldCtx.TYPE().getText())
            );
        }

        schemas.put(varName, schema);
        exporter.registerSchema(schema);

        return null;
    }

    @Override
    public Object visitVarDecl(VarDeclContext ctx) {
        String name = ctx.ID().getText();
        DataType type = DataType.fromString(ctx.TYPE().getText());
        Object val = visit(ctx.expr());

        if (type == DataType.FLOAT && val instanceof Integer i) {
            val = i.doubleValue();
        }

        memoryScopes.peek().put(name, val);

        return null;
    }

    @Override
    public Object visitAssignment(AssignmentContext ctx) {
        setVariable(ctx.ID().getText(), visit(ctx.expr()));

        return null;
    }

    @Override
    public Object visitEmitStmt(EmitStmtContext ctx) {
        SchemaDefinition schema = schemas.get(ctx.ID().getText());
        List<Object> evaluatedValues = new ArrayList<>();

        for (ExprContext exprCtx : ctx.expr()) {
            evaluatedValues.add(visit(exprCtx));
        }

        exporter.emitRecord(schema, evaluatedValues);

        return null;
    }

    @Override
    public Object visitBlock(BlockContext ctx) {
        memoryScopes.push(new HashMap<>());
        visitChildren(ctx);
        memoryScopes.pop();

        return null;
    }

    @Override
    public Object visitIfStmt(IfStmtContext ctx) {
        boolean condition = (boolean) visit(ctx.expr());

        if (condition) {
            visit(ctx.block(0));
        } else if (ctx.block().size() > 1) {
            visit(ctx.block(1));
        }

        return null;
    }

    @Override
    public Object visitForStmt(ForStmtContext ctx) {
        memoryScopes.push(new HashMap<>());
        visit(ctx.forInit());

        while ((boolean) visit(ctx.expr())) {
            for (StatementContext stmt : ctx.block().statement()) {
                visit(stmt);
            }

            visit(ctx.forStep());
        }

        memoryScopes.pop();

        return null;
    }

    @Override
    public Object visitForInitDecl(ForInitDeclContext ctx) {
        memoryScopes.peek().put(ctx.ID().getText(), visit(ctx.expr()));

        return null;
    }

    @Override
    public Object visitForInitAssign(ForInitAssignContext ctx) {
        setVariable(ctx.ID().getText(), visit(ctx.expr()));

        return null;
    }

    @Override
    public Object visitForStep(ForStepContext ctx) {
        setVariable(ctx.ID().getText(), visit(ctx.expr()));

        return null;
    }

    @Override
    public Object visitMulDivExpr(MulDivExprContext ctx) {
        Object l = visit(ctx.LEFT);
        Object r = visit(ctx.RIGHT);
        String op = ctx.op.getText();

        if (l instanceof Double || r instanceof Double) {
            double ld = ((Number) l).doubleValue();
            double rd = ((Number) r).doubleValue();

            return op.equals("*") ? ld * rd : ld / rd;
        }

        int li = (Integer) l;
        int ri = (Integer) r;

        return switch (op) {
        case "*" -> li * ri;
        case "/" -> li / ri;
        default -> li % ri;
        };
    }

    @Override
    public Object visitAddSubExpr(AddSubExprContext ctx) {
        Object l = visit(ctx.LEFT);
        Object r = visit(ctx.RIGHT);
        String op = ctx.op.getText();

        if (op.equals("+") && (l instanceof String && r instanceof String)) {
            return String.valueOf(l) + String.valueOf(r);
        }

        if (l instanceof Double || r instanceof Double) {
            double ld = ((Number) l).doubleValue();
            double rd = ((Number) r).doubleValue();

            return op.equals("+") ? ld + rd : ld - rd;
        }

        int li = (Integer) l;
        int ri = (Integer) r;

        return op.equals("+") ? li + ri : li - ri;
    }

    @Override
    public Object visitRelExpr(RelExprContext ctx) {
        Object l = visit(ctx.LEFT);
        Object r = visit(ctx.RIGHT);
        String op = ctx.op.getText();

        if (op.equals("==")) {
            return Objects.equals(l, r);
        }

        if (op.equals("!=")) {
            return !Objects.equals(l, r);
        }

        double ld = ((Number) l).doubleValue();
        double rd = ((Number) r).doubleValue();

        return switch (op) {
        case "<" -> ld < rd;
        case ">" -> ld > rd;
        case "<=" -> ld <= rd;
        case ">=" -> ld >= rd;
        default -> false;
        };
    }

    @Override
    public Object visitFakeName(FakeNameContext ctx) {
        var rng = ThreadLocalRandom.current();

        return FIRST_NAMES.get(rng.nextInt(FIRST_NAMES.size())) + " "
            + LAST_NAMES.get(rng.nextInt(LAST_NAMES.size()));
    }

    @Override
    public Object visitFakeEmail(FakeEmailContext ctx) {
        var rng = ThreadLocalRandom.current();

        String first = FIRST_NAMES.get(rng.nextInt(FIRST_NAMES.size()))
            .toLowerCase();

        String last = LAST_NAMES.get(rng.nextInt(LAST_NAMES.size()))
            .toLowerCase();

        return first + "." + last + rng.nextInt(100) + "@"
            + DOMAINS.get(rng.nextInt(DOMAINS.size()));
    }

    @Override
    public Object visitFakeBool(FakeBoolContext ctx) {
        return ThreadLocalRandom.current().nextBoolean();
    }

    @Override
    public Object visitFakeInt(FakeIntContext ctx) {
        int min = (Integer) visit(ctx.expr(0));
        int max = (Integer) visit(ctx.expr(1));

        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    @Override
    public Object visitFakeFloat(FakeFloatContext ctx) {
        double min = ((Number) visit(ctx.expr(0))).doubleValue();
        double max = ((Number) visit(ctx.expr(1))).doubleValue();
        double raw = ThreadLocalRandom.current().nextDouble(min, max);

        return Math.round(raw * 100.0) / 100.0; // 2 casas decimais
    }

    @Override
    public Object visitParenExpr(ParenExprContext ctx) {
        return visit(ctx.expr());
    }

    @Override
    public Object visitIntLiteral(IntLiteralContext ctx) {
        return Integer.parseInt(ctx.INT().getText());
    }

    @Override
    public Object visitFloatLiteral(FloatLiteralContext ctx) {
        return Double.parseDouble(ctx.FLOAT().getText());
    }

    @Override
    public Object visitStringLiteral(StringLiteralContext ctx) {
        String raw = ctx.STRING().getText();

        return raw.substring(1, raw.length() - 1);
    }

    @Override
    public Object visitBoolLiteral(BoolLiteralContext ctx) {
        return Boolean.parseBoolean(ctx.BOOL().getText());
    }

    @Override
    public Object visitVarRef(VarRefContext ctx) {
        return getVariable(ctx.ID().getText());
    }
}