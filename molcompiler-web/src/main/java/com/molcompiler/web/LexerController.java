package com.molcompiler.web;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LexerController {

    private final AnalisisService analisisService;

    public LexerController(AnalisisService analisisService) {
        this.analisisService = analisisService;
    }

    @PostMapping(path = "/api/lexer", consumes = "text/plain")
    public AnalisisService.ResultadoLexico analizar(@RequestBody(required = false) String texto) {
        return analisisService.analizarLexico(texto);
    }
}
