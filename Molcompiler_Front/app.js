async function analizarCodigo(texto, signal) {
    const respuesta = await fetch("/api/analisis", {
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
const botonArbol = document.getElementById("btn-ast");
const botonDerivacion = document.getElementById("btn-deriv");
const vistaSintactica = document.getElementById("syntax-preview");
const tituloVista = document.getElementById("syntax-preview-title");
const contenidoVista = document.getElementById("syntax-preview-content");
const codigoVista = document.getElementById("syntax-preview-source");
let solicitudActual = null;
let resultadoSintactico = null;

function actualizarResultadoSintactico(resultado, texto = "") {
    resultadoSintactico = resultado;
    codigoVista.textContent = texto;
    botonArbol.disabled = !resultado?.arbol;
    botonDerivacion.disabled = !resultado?.derivacion.length;
}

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
    actualizarResultadoSintactico(null);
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
        const resultado = await analizarCodigo(texto, solicitud.signal);
        if (solicitud.signal.aborted) return;
        const { tokens, erroresLexicos, erroresSintacticos } = resultado;

        for (const { tipo, texto: lexema } of tokens) {
            const fila = tabla.insertRow();
            fila.insertCell().textContent = tipo;
            fila.insertCell().textContent = lexema;
        }

        const errores = [];
        if (erroresLexicos.length) errores.push(`Errores léxicos\n${erroresLexicos.join("\n")}`);
        if (erroresSintacticos.length) errores.push(`Errores sintácticos\n${erroresSintacticos.join("\n")}`);
        salida.value = errores.length
            ? errores.join("\n\n")
            : `Análisis léxico y sintáctico completado. Tokens encontrados: ${tokens.length}.`;
        actualizarResultadoSintactico(resultado, texto);
    } catch (error) {
        if (!solicitud.signal.aborted) {
            salida.value = `No se pudo ejecutar el análisis. ${error.message}`;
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
    actualizarResultadoSintactico(null);
    actualizarNumerosDeLinea();
    editor.focus();
});

function crearNodoSintactico({ etiqueta, hijos }) {
    const item = document.createElement("li");
    const nodo = document.createElement("code");
    nodo.className = hijos.length ? "syntax-node" : "syntax-node syntax-node-leaf";
    nodo.textContent = etiqueta;
    item.append(nodo);

    if (hijos.length) {
        const ramas = document.createElement("ul");
        ramas.append(...hijos.map(crearNodoSintactico));
        item.append(ramas);
    }
    return item;
}

botonArbol.addEventListener("click", () => {
    const arbol = document.createElement("ul");
    arbol.className = "syntax-tree";
    arbol.append(crearNodoSintactico(resultadoSintactico.arbol));
    tituloVista.textContent = "Árbol sintáctico";
    vistaSintactica.classList.add("syntax-preview-tree");
    contenidoVista.replaceChildren(arbol);
    vistaSintactica.showModal();
});

botonDerivacion.addEventListener("click", () => {
    const pasos = document.createElement("ol");
    pasos.className = "syntax-steps";
    for (const regla of resultadoSintactico.derivacion) {
        const paso = document.createElement("li");
        const produccion = document.createElement("code");
        produccion.textContent = regla;
        paso.append(produccion);
        pasos.append(paso);
    }
    tituloVista.textContent = "Derivación";
    vistaSintactica.classList.remove("syntax-preview-tree");
    contenidoVista.replaceChildren(pasos);
    vistaSintactica.showModal();
});
