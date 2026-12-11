package com.molcompiler.web;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
class AnalisisControllerTests {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void configurarMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void analizaMultiplesSentenciasYAgrupaDerivaciones() throws Exception {
        String codigo = """
                reaction _pirita = FeS2 + O2 -> Fe2O3 + SO2;
                balance _pirita;
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", empty()))
                .andExpect(jsonPath("$.erroresSemanticos", empty()))
                .andExpect(jsonPath("$.resultadosSemanticos", hasSize(1)))
                .andExpect(jsonPath("$.resultadosSemanticos[0].titulo", is("Balanceo de _pirita")))
                .andExpect(jsonPath("$.resultadosSemanticos[0].bloques[*].tipo", hasItems("paso", "matriz", "texto", "destacado")))
                .andExpect(jsonPath("$.resultadosSemanticos[0].bloques[*].contenido",
                        hasItem("Resultado final: 4FeS2 + 11O2 -> 2Fe2O3 + 8SO2")))
                .andExpect(jsonPath("$.arbol.etiqueta", is("PROGRAMA")))
                .andExpect(jsonPath("$.arbol.hijos", hasSize(2)))
                .andExpect(jsonPath("$.derivaciones", hasSize(2)))
                .andExpect(jsonPath("$.derivaciones[0].titulo", is("Derivación #1")))
                .andExpect(jsonPath("$.derivaciones[0].pasos[0]", is("S → D id = E ;")))
                .andExpect(jsonPath("$.derivaciones[0].pasos", everyItem(not(startsWith("Derivación")))))
                .andExpect(jsonPath("$.derivaciones[1].titulo", is("Derivación #2")))
                .andExpect(jsonPath("$.derivaciones[1].pasos[0]", is("Q → balance")));
    }

    @Test
    void soportaTodasLasReglasDeLaGramatica() throws Exception {
        String codigo = """
                compare _c1 = 2H2 + O2 -> 2H2O;
                mass Ca(OH)2;
                validate _c1;
                _mezcla = NaCl + H2O;
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", empty()))
                .andExpect(jsonPath("$.arbol.hijos", hasSize(4)))
                .andExpect(jsonPath("$.derivaciones", hasSize(4)));
    }

    @Test
    void ocultaArbolYDerivacionesCuandoHayErroresSintacticos() throws Exception {
        String codigo = """
                reaction _mala = H2 + O2;
                balance _otra;
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", hasSize(1)))
                .andExpect(jsonPath("$.erroresSintacticos[0]", containsString("flecha '->'")))
                .andExpect(jsonPath("$.erroresSemanticos", empty()))
                .andExpect(jsonPath("$.resultadosSemanticos", empty()))
                .andExpect(jsonPath("$.arbol", nullValue()))
                .andExpect(jsonPath("$.derivaciones", empty()));
    }

    @Test
    void reportaNumeroDeLineaEnErroresLexicosYOcultaArbol() throws Exception {
        String codigo = "balance _ok;\nmass Xx;";

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", hasSize(1)))
                .andExpect(jsonPath("$.erroresLexicos[0]", startsWith("Línea 2 - ")))
                .andExpect(jsonPath("$.arbol", nullValue()))
                .andExpect(jsonPath("$.derivaciones", empty()));
    }

    @Test
    void balanceaAguaConGaussJordanSinErrores() throws Exception {
        String codigo = """
                reaction _agua = H2 + O2 -> H2O;
                balance _agua;
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", empty()))
                .andExpect(jsonPath("$.erroresSemanticos", empty()))
                .andExpect(jsonPath("$.resultadosSemanticos", hasSize(1)))
                .andExpect(jsonPath("$.resultadosSemanticos[0].titulo", is("Balanceo de _agua")))
                .andExpect(jsonPath("$.resultadosSemanticos[0].bloques[*].contenido",
                        hasItem("Resultado final: 2H2 + O2 -> 2H2O")));
    }

    @Test
    void balanceaReaccionConParentesisYSubindices() throws Exception {
        String codigo = """
                reaction _sulfato = Al + H2SO4 -> Al2(SO4)3 + H2;
                balance _sulfato;
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", empty()))
                .andExpect(jsonPath("$.erroresSemanticos", empty()))
                .andExpect(jsonPath("$.resultadosSemanticos", hasSize(1)))
                .andExpect(jsonPath("$.resultadosSemanticos[0].titulo", is("Balanceo de _sulfato")))
                .andExpect(jsonPath("$.resultadosSemanticos[0].bloques[*].contenido",
                        hasItem("Resultado final: 2Al + 3H2SO4 -> Al2S3O12 + 3H2")));
    }

    @Test
    void balanceaReaccionConVariosCompuestosConParentesis() throws Exception {
        String codigo = """
                reaction _fosfato = Ca(OH)2 + H3PO4 -> Ca3(PO4)2 + H2O;
                balance _fosfato;
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", empty()))
                .andExpect(jsonPath("$.erroresSemanticos", empty()))
                .andExpect(jsonPath("$.resultadosSemanticos", hasSize(1)))
                .andExpect(jsonPath("$.resultadosSemanticos[0].bloques[*].contenido",
                        hasItem("Resultado final: 3CaO2H2 + 2H3PO4 -> Ca3P2O8 + 6H2O")));
    }

    @Test
    void balanceaMultiplesReaccionesEnUnMismoPrograma() throws Exception {
        String codigo = """
                reaction _agua = H2 + O2 -> H2O;
                reaction _cal = Ca + H2O -> Ca(OH)2 + H2;
                balance _agua;
                balance _cal;
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", empty()))
                .andExpect(jsonPath("$.erroresSemanticos", empty()))
                .andExpect(jsonPath("$.resultadosSemanticos", hasSize(2)))
                .andExpect(jsonPath("$.resultadosSemanticos[0].titulo", is("Balanceo de _agua")))
                .andExpect(jsonPath("$.resultadosSemanticos[1].titulo", is("Balanceo de _cal")))
                .andExpect(jsonPath("$.resultadosSemanticos[1].bloques[*].contenido",
                        hasItem("Resultado final: Ca + 2H2O -> CaO2H2 + H2")));
    }

    @Test
    void reportaErroresLexicosYSintacticosJuntosSinEjecutarSemantico() throws Exception {
        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("reaction _mala = H2@ + O2;"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", hasSize(1)))
                .andExpect(jsonPath("$.erroresLexicos[0]", startsWith("Línea 1 - ")))
                .andExpect(jsonPath("$.erroresSintacticos", hasSize(1)))
                .andExpect(jsonPath("$.erroresSemanticos", empty()))
                .andExpect(jsonPath("$.resultadosSemanticos", empty()))
                .andExpect(jsonPath("$.arbol", nullValue()))
                .andExpect(jsonPath("$.derivaciones", empty()));
    }

    @Test
    void sirveArchivosEstaticosDelFrontend() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MolCompiler")))
                .andExpect(content().string(containsString("id=\"console-output\"")));

        mockMvc.perform(get("/app.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/analisis")));
    }

    @Test
    void reportaErrorSemanticoSiVariableNoEstaDeclaradaYMantieneArbol() throws Exception {
        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("balance _inexistente;"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", empty()))
                .andExpect(jsonPath("$.erroresSemanticos", hasSize(1)))
                .andExpect(jsonPath("$.erroresSemanticos[0]", containsString("_inexistente")))
                .andExpect(jsonPath("$.resultadosSemanticos", empty()))
                .andExpect(jsonPath("$.arbol.etiqueta", is("PROGRAMA")))
                .andExpect(jsonPath("$.derivaciones", hasSize(1)));
    }

    @Test
    void descartaComentariosDeUnaLineaYMultilineaSinAfectarAnalisis() throws Exception {
        String codigo = """
                // Reacción de síntesis de agua
                /* Comentario en
                   múltiples líneas */
                reaction _agua = H2 + O2 -> H2O; // declaración
                balance _agua; /* balanceo final */
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", empty()))
                .andExpect(jsonPath("$.erroresSemanticos", empty()))
                .andExpect(jsonPath("$.resultadosSemanticos", hasSize(1)))
                .andExpect(jsonPath("$.resultadosSemanticos[0].bloques[*].contenido",
                        hasItem("Resultado final: 2H2 + O2 -> 2H2O")));
    }

    @Test
    void reportaLineaExactaDespuesDeComentarioMultilineaYDetectaComentarioSinCerrar() throws Exception {
        String conErrorEnLinea4 = """
                /* linea 1
                   linea 2
                   linea 3 */
                mass Xx;
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(conErrorEnLinea4))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", hasSize(1)))
                .andExpect(jsonPath("$.erroresLexicos[0]", startsWith("Línea 4 - ")))
                .andExpect(jsonPath("$.arbol", nullValue()));

        String comentarioAbierto = "balance _ok;\n/* comentario sin cerrar";

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(comentarioAbierto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", hasSize(1)))
                .andExpect(jsonPath("$.erroresLexicos[0]", startsWith("Línea 2 - ")))
                .andExpect(jsonPath("$.erroresLexicos[0]", containsString("sin cerrar")))
                .andExpect(jsonPath("$.arbol", nullValue()));
    }

    @Test
    void manejaEntradaVaciaSinErrores() throws Exception {
        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("   \n  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokens", empty()))
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", empty()))
                .andExpect(jsonPath("$.arbol", nullValue()))
                .andExpect(jsonPath("$.derivaciones", empty()));
    }

    @Test
    void recuperaEnModoPanicoYReportaMultiplesErroresSintacticos() throws Exception {
        String codigo = """
                reaction _uno = H2 + O2;
                mass ;
                """;

        mockMvc.perform(post("/api/analisis")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.erroresLexicos", empty()))
                .andExpect(jsonPath("$.erroresSintacticos", hasSize(2)))
                .andExpect(jsonPath("$.arbol", nullValue()))
                .andExpect(jsonPath("$.derivaciones", empty()));
    }

    @Test
    void mantieneCompatibilidadConEndpointLexer() throws Exception {
        mockMvc.perform(post("/api/lexer")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("2H2 + O2 -> 2H2O"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errores", empty()))
                .andExpect(jsonPath("$.tokens", hasSize(11)))
                .andExpect(jsonPath("$.tokens[0].tipo", is("COEFFICIENT")))
                .andExpect(jsonPath("$.tokens[0].texto", is("2")))
                .andExpect(jsonPath("$.tokens[2].tipo", is("SUBSCRIPT")))
                .andExpect(jsonPath("$.tokens[2].texto", is("2")));
    }
}
