async function analizarConLexer(texto, signal) {
    const respuesta = await fetch("/api/lexer", {
        method: "POST",
        headers: { "Content-Type": "text/plain; charset=UTF-8" },
        body: texto,
        signal
    });

    if (!respuesta.ok) {
        throw new Error(`La solicitud falló con HTTP ${respuesta.status}`);
    }

    return respuesta.json();
}

const editor = document.getElementById("code-editor");
const numerosDeLinea = document.querySelector(".line-numbers");
const ejecutar = document.getElementById("btn-run");
const limpiar = document.getElementById("btn-clear");
const tabla = document.getElementById("lexical-body");
const salida = document.getElementById("console-output");
let solicitudActual = null;

function actualizarNumerosDeLinea() {
    const total = editor.value.split("\n").length;
    numerosDeLinea.textContent = Array.from({ length: total }, (_, indice) => indice + 1).join("\n");
    numerosDeLinea.scrollTop = editor.scrollTop;
}

editor.addEventListener("input", actualizarNumerosDeLinea);
editor.addEventListener("scroll", () => {
    numerosDeLinea.scrollTop = editor.scrollTop;
});
actualizarNumerosDeLinea();

ejecutar.addEventListener("click", async () => {
    tabla.replaceChildren();
    const texto = editor.value;
    if (!texto.trim()) {
        salida.value = "Escribe código en el editor para analizarlo.";
        editor.focus();
        return;
    }

    const solicitud = new AbortController();
    solicitudActual = solicitud;
    ejecutar.disabled = true;
    salida.value = "Analizando…";

    try {
        const { tokens, errores } = await analizarConLexer(texto, solicitud.signal);
        if (solicitud.signal.aborted) return;

        for (const { tipo, texto: lexema } of tokens) {
            const fila = tabla.insertRow();
            fila.insertCell().textContent = tipo;
            fila.insertCell().textContent = lexema;
        }

        salida.value = errores.length
            ? errores.join("\n")
            : `Análisis léxico completado. Tokens encontrados: ${tokens.length}.`;
    } catch (error) {
        if (!solicitud.signal.aborted) {
            salida.value = `No se pudo ejecutar el análisis léxico. ${error.message}`;
        }
    } finally {
        if (solicitudActual === solicitud) {
            solicitudActual = null;
            ejecutar.disabled = false;
        }
    }
});

limpiar.addEventListener("click", () => {
    solicitudActual?.abort();
    solicitudActual = null;
    ejecutar.disabled = false;
    editor.value = "";
    tabla.replaceChildren();
    salida.value = "";
    actualizarNumerosDeLinea();
    editor.focus();
});
