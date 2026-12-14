package com.uepb.compiler;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

import com.uepb.MockForgeLexer;
import com.uepb.MockForgeParser;
import com.uepb.compiler.back.InterpreterVisitor;
import com.uepb.compiler.back.JsonExporter;
import com.uepb.compiler.back.OutputExporter;
import com.uepb.compiler.back.SqlExporter;
import com.uepb.compiler.front.SemanticVisitor;
import com.uepb.gui.GuiVizualizerTask;
import com.uepb.interfaces.CompilerEngine;

public class Antlr4BasicExample implements CompilerEngine {

    @Override
    public void execute(File input, File output, boolean verbose)
        throws IOException {
        String outputFilePath = output.getPath();

        if (!outputFilePath.endsWith(".json")
            && !outputFilePath.endsWith(".sql")) {
            throw new IllegalArgumentException(
                "Arquivo de saída inválido. Tipos esperados: '.sql' ou '.json'"
            );
        }

        var charStream = CharStreams.fromPath(input.toPath());
        var lexer = new MockForgeLexer(charStream);

        lexer.removeErrorListeners();
        lexer.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(
                Recognizer<?, ?> recognizer, Object offendingSymbol, int line,
                int column, String message, RecognitionException error
            ) {
                throw new IllegalArgumentException(
                    "Erro de léxico [%d, %d]: %s"
                        .formatted(line, column, message),
                    error
                );
            }
        });

        var tokens = new CommonTokenStream(lexer);
        var parser = new MockForgeParser(tokens);
        var tree = parser.program();

        if (parser.getNumberOfSyntaxErrors() > 0) {
            throw new IllegalArgumentException("Erro de sintaxe.");
        }

        var nextToken = parser.getCurrentToken();

        if (nextToken.getType() != Token.EOF) {
            throw new IllegalArgumentException(
                "Erro de sintaxe [%d, %d]: token inesperado '%s'.".formatted(
                    nextToken.getLine(), nextToken.getCharPositionInLine(),
                    nextToken.getText()
                )
            );
        }

        if (verbose) {
            var guiTask = new GuiVizualizerTask(parser, tree);
            guiTask.run();
        }

        SemanticVisitor semanticVisitor = new SemanticVisitor();
        semanticVisitor.visit(tree);

        OutputExporter exporter = outputFilePath.endsWith(".json")
            ? new JsonExporter()
            : new SqlExporter();

        InterpreterVisitor interpreter = new InterpreterVisitor(exporter);
        interpreter.visit(tree);

        Path finalOutputPath = Path.of("output", output.getName());
        Files.createDirectories(finalOutputPath.getParent());
        Files.writeString(finalOutputPath, exporter.buildOutput());
    }

}
