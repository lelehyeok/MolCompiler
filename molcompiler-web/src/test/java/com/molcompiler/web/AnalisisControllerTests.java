package com.molcompiler.web;

import static org.hamcrest.Matchers.*;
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
