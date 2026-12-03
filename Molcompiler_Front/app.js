async function analizarConLexer(texto) {
    const respuesta = await fetch("/api/lexer", {
        method: "POST",
        headers: { "Content-Type": "text/plain; charset=UTF-8" },
        body: texto
    });

    if (!respuesta.ok) {
        throw new Error(`La solicitud falló con HTTP ${respuesta.status}`);
    }

    return respuesta.json();
}