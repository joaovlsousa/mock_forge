package com.uepb.compiler;

import java.io.File;
import java.io.IOException;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

import com.uepb.MockForgeLexer;
import com.uepb.MockForgeParser;
import com.uepb.gui.GuiVizualizerTask;
import com.uepb.interfaces.CompilerEngine;

public class Antlr4BasicExample implements CompilerEngine {

    @Override
    public void execute(File input, File output, boolean verbose)
        throws IOException {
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
                    "Erro de sintaxe [%d, %d]: %s"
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
    }

}
