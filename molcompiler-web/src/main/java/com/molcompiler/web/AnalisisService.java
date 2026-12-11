package com.molcompiler.web;

import java.util.ArrayList;
import java.util.List;
import lexer.Lexer;
import lexer.Token;
import lexer.TokenType;
import org.springframework.stereotype.Service;
import parser.Nodos;
import parser.Parser;

@Service
public class AnalisisService {

    public record TokenWeb(String tipo, String texto) {}

    public record NodoWeb(String etiqueta, List<NodoWeb> hijos) {
        static NodoWeb desde(Nodos nodo) {
            if (nodo == null) {
                return null;
            }
            List<NodoWeb> hijosWeb = nodo.hijos == null
                    ? List.of()
                    : nodo.hijos.stream().map(NodoWeb::desde).toList();
            return new NodoWeb(nodo.etiqueta, hijosWeb);
        }
    }

    public record DerivacionWeb(String titulo, List<String> pasos) {}

    public record ResultadoLexico(List<TokenWeb> tokens, List<String> errores) {}

    public record ResultadoAnalisis(
            List<TokenWeb> tokens,
            List<String> erroresLexicos,
            List<String> erroresSintacticos,
            NodoWeb arbol,
            List<DerivacionWeb> derivaciones) {}

    private record EntradaLexica(List<Token> tokens, List<String> errores) {
        List<TokenWeb> tokensWeb() {
            return tokens.stream()
                    .filter(token -> token.getType() != TokenType.EOF)
                    .map(token -> new TokenWeb(token.getType().name(), token.getLexeme()))
                    .toList();
        }
    }

    public ResultadoLexico analizarLexico(String texto) {
        EntradaLexica entrada = tokenizarPorLineas(texto);
        return new ResultadoLexico(entrada.tokensWeb(), entrada.errores());
    }

    public ResultadoAnalisis analizarSintaxis(String texto) {
        if (texto == null || texto.isBlank()) {
            return new ResultadoAnalisis(List.of(), List.of(), List.of(), null, List.of());
        }

        EntradaLexica entrada = tokenizarPorLineas(texto);
        Parser parser = new Parser(entrada.tokens());
        parser.parse();

        List<String> erroresLexicos = entrada.errores();
        List<String> erroresSintacticos = List.copyOf(parser.getErroresSintacticos());
        boolean hayErrores = !erroresLexicos.isEmpty() || !erroresSintacticos.isEmpty();

        if (hayErrores) {
            return new ResultadoAnalisis(
                    entrada.tokensWeb(),
                    erroresLexicos,
                    erroresSintacticos,
                    null,
                    List.of());
        }

        Nodos raiz = parser.getRaiz();
        NodoWeb arbol = (raiz != null && !raiz.hijos.isEmpty()) ? NodoWeb.desde(raiz) : null;
        List<DerivacionWeb> derivaciones = construirDerivaciones(parser.getDerivaciones());

        return new ResultadoAnalisis(
                entrada.tokensWeb(),
                erroresLexicos,
                erroresSintacticos,
                arbol,
                derivaciones);
    }

    private EntradaLexica tokenizarPorLineas(String texto) {
        String entrada = texto == null ? "" : texto;
        List<Token> tokens = new ArrayList<>();
        List<String> errores = new ArrayList<>();

        String[] lineas = entrada.split("\\R", -1);
        for (int numLinea = 1; numLinea <= lineas.length; numLinea++) {
            String linea = lineas[numLinea - 1];
            if (linea.isBlank()) {
                continue;
            }

            Lexer lexer = new Lexer(linea);
            Token token = lexer.getNextToken();
            while (token.getType() != TokenType.EOF) {
                tokens.add(token);
                token = lexer.getNextToken();
            }

            for (String error : lexer.getErroresLexicos()) {
                errores.add("Línea " + numLinea + " - " + error);
            }
        }

        tokens.add(new Token(TokenType.EOF, ""));
        return new EntradaLexica(List.copyOf(tokens), List.copyOf(errores));
    }

    private List<DerivacionWeb> construirDerivaciones(List<List<String>> grupos) {
        List<DerivacionWeb> resultado = new ArrayList<>();
        int indice = 1;

        for (List<String> grupo : grupos) {
            List<String> limpios = grupo.stream()
                    .filter(paso -> paso != null && !paso.isBlank())
                    .toList();
            if (limpios.isEmpty()) {
                continue;
            }

            String titulo;
            List<String> pasos;
            if (limpios.get(0).startsWith("Derivación")) {
                titulo = limpios.get(0);
                pasos = limpios.subList(1, limpios.size());
            } else {
                titulo = "Derivación #" + indice;
                pasos = limpios;
            }

            resultado.add(new DerivacionWeb(titulo, List.copyOf(pasos)));
            indice++;
        }

        return List.copyOf(resultado);
    }
}
