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

const ejemploSintactico = {
    codigo: "reaction _agua = 2H2 + O2 -> 2H2O;\nbalance _agua;",
    arbol: { etiqueta: "PROGRAMA", hijos: [
        { etiqueta: "S", hijos: [
            { etiqueta: "D", hijos: [
                { etiqueta: "reaction", hijos: [] }
            ] },
            { etiqueta: "id(_agua)", hijos: [] },
            { etiqueta: "=", hijos: [] },
            { etiqueta: "E", hijos: [
                { etiqueta: "L", hijos: [
                    { etiqueta: "M", hijos: [
                        { etiqueta: "coef(2)", hijos: [] },
                        { etiqueta: "P", hijos: [
                            { etiqueta: "G", hijos: [
                                { etiqueta: "elem(H)", hijos: [] },
                                { etiqueta: "U", hijos: [
                                    { etiqueta: "sub(2)", hijos: [] }
                                ] }
                            ] }
                        ] }
                    ] },
                    { etiqueta: "+", hijos: [] },
                    { etiqueta: "L", hijos: [
                        { etiqueta: "M", hijos: [
                            { etiqueta: "P", hijos: [
                                { etiqueta: "G", hijos: [
                                    { etiqueta: "elem(O)", hijos: [] },
                                    { etiqueta: "U", hijos: [
                                        { etiqueta: "sub(2)", hijos: [] }
                                    ] }
                                ] }
                            ] }
                        ] }
                    ] }
                ] },
                { etiqueta: "→", hijos: [] },
                { etiqueta: "L", hijos: [
                    { etiqueta: "M", hijos: [
                        { etiqueta: "coef(2)", hijos: [] },
                        { etiqueta: "P", hijos: [
                            { etiqueta: "G", hijos: [
                                { etiqueta: "elem(H)", hijos: [] },
                                { etiqueta: "U", hijos: [
                                    { etiqueta: "sub(2)", hijos: [] }
                                ] }
                            ] },
                            { etiqueta: "P", hijos: [
                                { etiqueta: "G", hijos: [
                                    { etiqueta: "elem(O)", hijos: [] },
                                    { etiqueta: "U", hijos: [
                                        { etiqueta: "ε", hijos: [] }
                                    ] }
                                ] }
                            ] }
                        ] }
                    ] }
                ] }
            ] },
            { etiqueta: ";", hijos: [] }
        ] },
        { etiqueta: "S", hijos: [
            { etiqueta: "Q", hijos: [
                { etiqueta: "balance", hijos: [] }
            ] },
            { etiqueta: "id(_agua)", hijos: [] },
            { etiqueta: ";", hijos: [] }
        ] }
    ] },
    derivacion: [
        "S → D id = E ;",
        "D → reaction",
        "E → L → L",
        "M → coef P",
        "G → elem U",
        "U → sub",
        "P → G",
        "L → M + L",
        "M → P",
        "G → elem U",
        "U → sub",
        "P → G",
        "L → M",
        "M → coef P",
        "G → elem U",
        "U → sub",
        "P → G P",
        "G → elem U",
        "U → ε",
        "P → G",
        "L → M",
        "Q → balance",
        "S → Q id ;"
    ]
};

const vistaSintactica = document.getElementById("syntax-preview");
const tituloVista = document.getElementById("syntax-preview-title");
const contenidoVista = document.getElementById("syntax-preview-content");
document.getElementById("syntax-preview-source").textContent = ejemploSintactico.codigo;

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

document.getElementById("btn-ast").addEventListener("click", () => {
    const arbol = document.createElement("ul");
    arbol.className = "syntax-tree";
    arbol.append(crearNodoSintactico(ejemploSintactico.arbol));
    tituloVista.textContent = "Árbol sintáctico";
    vistaSintactica.classList.add("syntax-preview-tree");
    contenidoVista.replaceChildren(arbol);
    vistaSintactica.showModal();
});

document.getElementById("btn-deriv").addEventListener("click", () => {
    const pasos = document.createElement("ol");
    pasos.className = "syntax-steps";
    for (const regla of ejemploSintactico.derivacion) {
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
