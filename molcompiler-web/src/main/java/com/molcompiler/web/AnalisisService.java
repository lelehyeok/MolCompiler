package com.molcompiler.web;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lexer.Lexer;
import lexer.Token;
import lexer.TokenType;
import org.springframework.stereotype.Service;
import parser.Nodos;
import parser.Parser;
import semantic.SemanticAnalyzer;

@Service
public class AnalisisService {

    private static final Pattern PATRON_PRE = Pattern.compile("<pre[^>]*>(.*?)</pre>", Pattern.DOTALL);
    private static final Pattern PATRON_BR = Pattern.compile("(?i)<br\\s*/?>");
    private static final Pattern PATRON_ETIQUETA = Pattern.compile("<[^>]+>");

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

    public record BloqueResultado(String tipo, String contenido) {}

    public record ResultadoSemanticoWeb(String titulo, List<BloqueResultado> bloques) {}

    public record ResultadoLexico(List<TokenWeb> tokens, List<String> errores) {}

    public record ResultadoAnalisis(
            List<TokenWeb> tokens,
            List<String> erroresLexicos,
            List<String> erroresSintacticos,
            List<String> erroresSemanticos,
            List<ResultadoSemanticoWeb> resultadosSemanticos,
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
            return new ResultadoAnalisis(
                    List.of(), List.of(), List.of(), List.of(), List.of(), null, List.of());
        }

        EntradaLexica entrada = tokenizarPorLineas(texto);
        Parser parser = new Parser(entrada.tokens());
        parser.parse();

        List<String> erroresLexicos = entrada.errores();
        List<String> erroresSintacticos = List.copyOf(parser.getErroresSintacticos());
        boolean hayErroresPrevios = !erroresLexicos.isEmpty() || !erroresSintacticos.isEmpty();

        if (hayErroresPrevios) {
            return new ResultadoAnalisis(
                    entrada.tokensWeb(),
                    erroresLexicos,
                    erroresSintacticos,
                    List.of(),
                    List.of(),
                    null,
                    List.of());
        }

        Nodos raiz = parser.getRaiz();
        NodoWeb arbol = (raiz != null && !raiz.hijos.isEmpty()) ? NodoWeb.desde(raiz) : null;
        List<DerivacionWeb> derivaciones = construirDerivaciones(parser.getDerivaciones());

        SemanticAnalyzer semantico = new SemanticAnalyzer();
        semantico.analizar(raiz);

        List<String> erroresSemanticos = List.copyOf(semantico.getErroresSemanticos());
        List<ResultadoSemanticoWeb> resultadosSemanticos = erroresSemanticos.isEmpty()
                ? semantico.getResultados().stream().map(this::convertirResultadoSemantico).toList()
                : List.of();

        return new ResultadoAnalisis(
                entrada.tokensWeb(),
                erroresLexicos,
                erroresSintacticos,
                erroresSemanticos,
                resultadosSemanticos,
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

    private ResultadoSemanticoWeb convertirResultadoSemantico(String crudo) {
        if (crudo == null || crudo.isBlank()) {
            return new ResultadoSemanticoWeb("Resultado", List.of());
        }

        String titulo = "Resultado semántico";
        String cuerpo = crudo;
        int separador = crudo.indexOf(':');
        if (separador > 0 && !crudo.substring(0, separador).contains("<")) {
            titulo = crudo.substring(0, separador).trim();
            cuerpo = crudo.substring(separador + 1);
        }

        List<BloqueResultado> bloques = new ArrayList<>();
        Matcher matcher = PATRON_PRE.matcher(cuerpo);
        int cursor = 0;

        while (matcher.find()) {
            agregarBloquesTexto(cuerpo.substring(cursor, matcher.start()), bloques);
            String matriz = limpiarMatriz(matcher.group(1));
            if (!matriz.isEmpty()) {
                bloques.add(new BloqueResultado("matriz", matriz));
            }
            cursor = matcher.end();
        }
        agregarBloquesTexto(cuerpo.substring(cursor), bloques);

        return new ResultadoSemanticoWeb(titulo, List.copyOf(bloques));
    }

    private void agregarBloquesTexto(String fragmento, List<BloqueResultado> bloques) {
        if (fragmento == null || fragmento.isBlank()) {
            return;
        }
        String conSaltos = PATRON_BR.matcher(fragmento).replaceAll("\n");
        String sinHtml = PATRON_ETIQUETA.matcher(conSaltos).replaceAll("");
        for (String linea : sinHtml.split("\\R")) {
            String limpia = linea.trim();
            if (limpia.isEmpty()) {
                continue;
            }
            if (limpia.startsWith("[PASO ")) {
                bloques.add(new BloqueResultado("paso", limpia));
            } else if (limpia.startsWith("Resultado final:")) {
                bloques.add(new BloqueResultado("destacado", limpia));
            } else {
                bloques.add(new BloqueResultado("texto", limpia));
            }
        }
    }

    private String limpiarMatriz(String contenidoPre) {
        String conSaltos = PATRON_BR.matcher(contenidoPre).replaceAll("\n");
        String sinHtml = PATRON_ETIQUETA.matcher(conSaltos).replaceAll("");
        List<String> filas = new ArrayList<>();
        for (String fila : sinHtml.split("\\R")) {
            String sinEspacioFinal = fila.stripTrailing();
            if (!sinEspacioFinal.isBlank()) {
                filas.add(sinEspacioFinal);
            }
        }
        return String.join("\n", filas);
    }
}
