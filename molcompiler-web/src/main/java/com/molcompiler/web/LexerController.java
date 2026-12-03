package com.molcompiler.web;

import java.util.ArrayList;
import java.util.List;
import lexer.Lexer;
import lexer.Token;
import lexer.TokenType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LexerController {

    public record TokenWeb(String tipo, String texto) {}

    public record Resultado(List<TokenWeb> tokens, List<String> errores) {}

    @PostMapping(path = "/api/lexer", consumes = "text/plain")
    public Resultado analizar(@RequestBody(required = false) String texto) {
        Lexer lexer = new Lexer(texto == null ? "" : texto);
        List<TokenWeb> tokens = new ArrayList<>();

        Token token = lexer.getNextToken();
        while (token.getType() != TokenType.EOF) {
            tokens.add(new TokenWeb(token.getType().name(), token.getLexeme()));
            token = lexer.getNextToken();
        }

        return new Resultado(tokens, lexer.getErroresLexicos());
    }
}