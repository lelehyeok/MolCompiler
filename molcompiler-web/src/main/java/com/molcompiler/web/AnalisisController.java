package com.molcompiler.web;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AnalisisController {

    private final AnalisisService analisisService;

    public AnalisisController(AnalisisService analisisService) {
        this.analisisService = analisisService;
    }

    @PostMapping(path = "/api/analisis", consumes = "text/plain")
    public AnalisisService.ResultadoAnalisis analizar(@RequestBody(required = false) String texto) {
        return analisisService.analizarSintaxis(texto);
    }
}
