package com.molcompiler.web;

import java.util.ArrayList;
import java.util.List;
import lexer.Lexer;
import lexer.Token;
import lexer.TokenType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import parser.Nodos;
import parser.Parser;

@RestController
public class LexerController {

    public record TokenWeb(String tipo, String texto) {}

    public record Resultado(List<TokenWeb> tokens, List<String> errores) {}

    public record ResultadoAnalisis(List<TokenWeb> tokens, List<String> erroresLexicos,
            List<String> erroresSintacticos, Nodos arbol, List<String> derivacion) {}

    private record EntradaLexica(List<Token> tokens, List<String> errores) {
        List<TokenWeb> tokensWeb() {
            return tokens.stream()
                    .filter(token -> token.getType() != TokenType.EOF)
                    .map(token -> new TokenWeb(token.getType().name(), token.getLexeme()))
                    .toList();
        }
    }

    @PostMapping(path = "/api/lexer", consumes = "text/plain")
    public Resultado analizar(@RequestBody(required = false) String texto) {
        EntradaLexica entrada = tokenizar(texto);
        return new Resultado(entrada.tokensWeb(), entrada.errores());
    }

    @PostMapping(path = "/api/analisis", consumes = "text/plain")
    public ResultadoAnalisis analizarSintaxis(@RequestBody(required = false) String texto) {
        EntradaLexica entrada = tokenizar(texto);
        Parser parser = new Parser(entrada.tokens());
        parser.parse();

        Nodos raiz = parser.getRaiz();
        return new ResultadoAnalisis(entrada.tokensWeb(), entrada.errores(),
                parser.getErroresSintacticos(), raiz.hijos.isEmpty() ? null : raiz,
                parser.getDerivacion().stream().filter(paso -> !paso.isBlank()).toList());
    }

    private EntradaLexica tokenizar(String texto) {
        Lexer lexer = new Lexer(texto == null ? "" : texto);
        List<Token> tokens = new ArrayList<>();
        Token token;
        do {
            token = lexer.getNextToken();
            tokens.add(token);
        } while (token.getType() != TokenType.EOF);

        return new EntradaLexica(tokens, lexer.getErroresLexicos());
    }
}
