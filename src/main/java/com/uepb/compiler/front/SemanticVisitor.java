package com.uepb.compiler.front;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.uepb.MockForgeBaseVisitor;
import com.uepb.MockForgeParser.*;
import com.uepb.exceptions.SemanticException;

public class SemanticVisitor extends MockForgeBaseVisitor<DataType> {
    private final SymbolTable symbolTable = new SymbolTable();

    public SymbolTable getSymbolTable() {
        return symbolTable;
    }

    @Override
    public DataType visitSchemaDecl(SchemaDeclContext ctx) {
        if (!symbolTable.isGlobalScope()) {
            throw new SemanticException(
                "Schemas só podem ser declarados no escopo global.",
                ctx.getStart()
            );
        }

        String varName = ctx.ID().getText();
        String rawTableName = ctx.STRING().getText();
        String tableName = rawTableName.substring(1, rawTableName.length() - 1);

        SchemaDefinition schema = new SchemaDefinition(tableName);
        Set<String> fieldNames = new HashSet<>();

        for (FieldDefContext fieldCtx : ctx.fieldDef()) {
            DataType fieldType = DataType.fromString(fieldCtx.TYPE().getText());
            String fieldName = fieldCtx.ID().getText();

            if (!fieldNames.add(fieldName)) {
                throw new SemanticException(
                    "Coluna duplicada '" + fieldName + "' no schema '" + varName
                        + "'.",
                    fieldCtx.ID().getSymbol()
                );
            }

            schema.addField(fieldName, fieldType);
        }

        if (!symbolTable.declareSchema(varName, schema)) {
            throw new SemanticException(
                "Identificador '" + varName + "' já foi declarado.",
                ctx.ID().getSymbol()
            );
        }

        return DataType.SCHEMA;
    }

    @Override
    public DataType visitVarDecl(VarDeclContext ctx) {
        DataType declaredType = DataType.fromString(ctx.TYPE().getText());
        String varName = ctx.ID().getText();
        DataType exprType = visit(ctx.expr());

        if (!symbolTable.declareVariable(varName, declaredType)) {
            throw new SemanticException(
                "Variável '" + varName + "' já declarada neste escopo.",
                ctx.ID().getSymbol()
            );
        }

        if (exprType != null && !isCompatible(declaredType, exprType)) {
            throw new SemanticException(
                "Não é possível atribuir " + exprType + " à variável '"
                    + varName + "' (" + declaredType + ").",
                ctx.expr().getStart()
            );
        }

        return declaredType;
    }

    @Override
    public DataType visitAssignment(AssignmentContext ctx) {
        String varName = ctx.ID().getText();
        DataType varType = symbolTable.getVariable(varName);

        if (varType == null) {
            throw new SemanticException(
                "Variável '" + varName + "' não foi declarada.",
                ctx.ID().getSymbol()
            );
        }

        DataType exprType = visit(ctx.expr());
        if (exprType != null && !isCompatible(varType, exprType)) {
            throw new SemanticException(
                "Tipo incompatível na atribuição para '" + varName
                    + "': esperado " + varType + ", encontrado " + exprType
                    + ".",
                ctx.expr().getStart()
            );
        }

        return varType;
    }

    @Override
    public DataType visitEmitStmt(EmitStmtContext ctx) {
        String schemaVar = ctx.ID().getText();
        SchemaDefinition schema = symbolTable.getSchema(schemaVar);

        if (schema == null) {
            throw new SemanticException(
                "'" + schemaVar
                    + "' não é um schema válido ou não foi declarado.",
                ctx.ID().getSymbol()
            );
        }

        List<ExprContext> args = ctx.expr();
        List<SchemaDefinition.Field> fields = schema.getFields();

        if (args.size() != fields.size()) {
            throw new SemanticException(
                "Schema '" + schemaVar + "' espera " + fields.size()
                    + " argumentos, mas recebeu " + args.size() + ".",
                ctx.getStart()
            );
        }

        for (int i = 0; i < args.size(); i++) {
            DataType argType = visit(args.get(i));
            DataType expectedType = fields.get(i).type();

            if (argType != null && !isCompatible(expectedType, argType)) {
                throw new SemanticException(
                    "Argumento " + (i + 1) + " ('" + fields.get(i).name()
                        + "') espera " + expectedType + ", mas recebeu "
                        + argType + ".",
                    args.get(i).getStart()
                );
            }
        }

        return null;
    }

    @Override
    public DataType visitBlock(BlockContext ctx) {
        symbolTable.enterScope();
        visitChildren(ctx);
        symbolTable.exitScope();

        return null;
    }

    @Override
    public DataType visitIfStmt(IfStmtContext ctx) {
        DataType condType = visit(ctx.expr());

        if (condType != null && condType != DataType.BOOL) {
            throw new SemanticException(
                "A condição do 'if' deve ser BOOL, encontrado " + condType
                    + ".",
                ctx.expr().getStart()
            );
        }

        ctx.block().forEach(this::visit);

        return null;
    }

    @Override
    public DataType visitForStmt(ForStmtContext ctx) {
        symbolTable.enterScope();
        visit(ctx.forInit());
        DataType condType = visit(ctx.expr());

        if (condType != null && condType != DataType.BOOL) {
            throw new SemanticException(
                "A condição do 'for' deve ser BOOL, encontrado " + condType
                    + ".",
                ctx.expr().getStart()
            );
        }

        visit(ctx.forStep());

        for (StatementContext stmt : ctx.block().statement()) {
            visit(stmt);
        }

        symbolTable.exitScope();

        return null;
    }

    @Override
    public DataType visitForInitDecl(ForInitDeclContext ctx) {
        DataType type = DataType.fromString(ctx.TYPE().getText());
        String name = ctx.ID().getText();
        DataType exprType = visit(ctx.expr());

        if (!symbolTable.declareVariable(name, type)) {
            throw new SemanticException(
                "Variável '" + name + "' já declarada.", ctx.ID().getSymbol()
            );
        }

        if (exprType != null && !isCompatible(type, exprType)) {
            throw new SemanticException(
                "Tipo incompatível na inicialização do 'for'.",
                ctx.expr().getStart()
            );
        }

        return type;
    }

    @Override
    public DataType visitForInitAssign(ForInitAssignContext ctx) {
        String name = ctx.ID().getText();
        DataType varType = symbolTable.getVariable(name);

        if (varType == null) {
            throw new SemanticException(
                "Variável '" + name + "' não declarada.", ctx.ID().getSymbol()
            );
        }

        DataType exprType = visit(ctx.expr());

        if (exprType != null && !isCompatible(varType, exprType)) {
            throw new SemanticException(
                "Tipo incompatível na inicialização do 'for'.",
                ctx.expr().getStart()
            );
        }

        return varType;
    }

    @Override
    public DataType visitForStep(ForStepContext ctx) {
        String name = ctx.ID().getText();
        DataType varType = symbolTable.getVariable(name);

        if (varType == null) {
            throw new SemanticException(
                "Variável '" + name + "' não declarada.", ctx.ID().getSymbol()
            );
        }

        DataType exprType = visit(ctx.expr());

        if (exprType != null && !isCompatible(varType, exprType)) {
            throw new SemanticException(
                "Tipo incompatível no incremento do 'for'.",
                ctx.expr().getStart()
            );
        }

        return varType;
    }

    @Override
    public DataType visitMulDivExpr(MulDivExprContext ctx) {
        DataType left = visit(ctx.LEFT);
        DataType right = visit(ctx.RIGHT);

        if (left != null && right != null && left.isNumeric()
            && right.isNumeric()) {
            if (ctx.op.getText().equals("%")
                && (left != DataType.INT || right != DataType.INT)) {
                throw new SemanticException(
                    "Operador '%' exige operandos INT.", ctx.op
                );
            }

            return (left == DataType.FLOAT || right == DataType.FLOAT)
                ? DataType.FLOAT
                : DataType.INT;
        }

        throw new SemanticException(
            "Operação '" + ctx.op.getText() + "' inválida entre " + left + " e "
                + right + ".",
            ctx.op
        );
    }

    @Override
    public DataType visitAddSubExpr(AddSubExprContext ctx) {
        DataType left = visit(ctx.LEFT);
        DataType right = visit(ctx.RIGHT);

        if (ctx.op.getText().equals("+") && left == DataType.STRING
            && right == DataType.STRING) {
            return DataType.STRING;
        }

        if (left != null && right != null && left.isNumeric()
            && right.isNumeric()) {
            return (left == DataType.FLOAT || right == DataType.FLOAT)
                ? DataType.FLOAT
                : DataType.INT;
        }

        throw new SemanticException(
            "Operação '" + ctx.op.getText() + "' inválida entre " + left + " e "
                + right + ".",
            ctx.op
        );
    }

    @Override
    public DataType visitRelExpr(RelExprContext ctx) {
        DataType left = visit(ctx.LEFT);
        DataType right = visit(ctx.RIGHT);
        String op = ctx.op.getText();

        if (op.equals("==") || op.equals("!=")) {
            if (left == right || (left != null && right != null
                && left.isNumeric() && right.isNumeric())) {
                return DataType.BOOL;
            }
        } else if (left != null && right != null && left.isNumeric()
            && right.isNumeric()) {
            return DataType.BOOL;
        }

        throw new SemanticException(
            "Comparação '" + op + "' inválida entre " + left + " e " + right
                + ".",
            ctx.op
        );
    }

    @Override
    public DataType visitFakeName(FakeNameContext ctx) {
        return DataType.STRING;
    }

    @Override
    public DataType visitFakeEmail(FakeEmailContext ctx) {
        return DataType.STRING;
    }

    @Override
    public DataType visitFakeBool(FakeBoolContext ctx) {
        return DataType.BOOL;
    }

    @Override
    public DataType visitFakeInt(FakeIntContext ctx) {
        if (visit(ctx.expr(0)) != DataType.INT
            || visit(ctx.expr(1)) != DataType.INT) {
            throw new SemanticException(
                "fake_int(min, max) exige dois argumentos INT.", ctx.getStart()
            );
        }

        return DataType.INT;
    }

    @Override
    public DataType visitFakeFloat(FakeFloatContext ctx) {
        DataType t1 = visit(ctx.expr(0));
        DataType t2 = visit(ctx.expr(1));

        if ((t1 != null && !t1.isNumeric())
            || (t2 != null && !t2.isNumeric())) {
            throw new SemanticException(
                "fake_float(min, max) exige argumentos numéricos.",
                ctx.getStart()
            );
        }

        return DataType.FLOAT;
    }

    @Override
    public DataType visitParenExpr(ParenExprContext ctx) {
        return visit(ctx.expr());
    }

    @Override
    public DataType visitIntLiteral(IntLiteralContext ctx) {
        return DataType.INT;
    }

    @Override
    public DataType visitFloatLiteral(FloatLiteralContext ctx) {
        return DataType.FLOAT;
    }

    @Override
    public DataType visitStringLiteral(StringLiteralContext ctx) {
        return DataType.STRING;
    }

    @Override
    public DataType visitBoolLiteral(BoolLiteralContext ctx) {
        return DataType.BOOL;
    }

    @Override
    public DataType visitVarRef(VarRefContext ctx) {
        String name = ctx.ID().getText();
        DataType type = symbolTable.getVariable(name);

        if (type == null) {
            throw new SemanticException(
                "Variável '" + name + "' não declarada.", ctx.ID().getSymbol()
            );
        }

        return type;
    }

    private boolean isCompatible(DataType target, DataType source) {
        if (target == source) {
            return true;
        }

        return target == DataType.FLOAT && source == DataType.INT;
    }
}