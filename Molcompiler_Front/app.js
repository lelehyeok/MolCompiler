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

function actualizarEstadoLimpiar() {
    const hayContenido = editor.value.length > 0 || tabla.rows.length > 0 || salida.childNodes.length > 0;
    limpiar.disabled = !hayContenido;
}

function crearSeccionConsola(clase, titulo, lineas, cierre = "") {
    const seccion = document.createElement("div");
    seccion.className = `console-section ${clase}`;

    if (titulo) {
        const encabezado = document.createElement("div");
        encabezado.className = "console-heading";
        encabezado.textContent = titulo;
        seccion.append(encabezado);
    }

    for (const textoLinea of lineas) {
        const linea = document.createElement("div");
        linea.className = "console-line";
        linea.textContent = textoLinea;
        seccion.append(linea);
    }

    if (cierre) {
        const pie = document.createElement("div");
        pie.className = "console-footer";
        pie.textContent = cierre;
        seccion.append(pie);
    }

    return seccion;
}

function crearTarjetaResultadoSemantico({ titulo, bloques }) {
    const tarjeta = document.createElement("div");
    tarjeta.className = "console-result-card";

    const encabezado = document.createElement("div");
    encabezado.className = "console-result-title";
    encabezado.textContent = `▶ ${titulo}`;
    tarjeta.append(encabezado);

    for (const { tipo, contenido } of bloques) {
        if (tipo === "matriz") {
            const matriz = document.createElement("pre");
            matriz.className = "console-matrix";
            matriz.textContent = contenido;
            tarjeta.append(matriz);
        } else if (tipo === "paso") {
            const paso = document.createElement("div");
            paso.className = "console-step-title";
            paso.textContent = contenido;
            tarjeta.append(paso);
        } else if (tipo === "destacado") {
            const final = document.createElement("div");
            final.className = "console-highlight";
            final.textContent = contenido;
            tarjeta.append(final);
        } else {
            const linea = document.createElement("div");
            linea.className = "console-line";
            linea.textContent = contenido;
            tarjeta.append(linea);
        }
    }

    return tarjeta;
}

function mostrarMensajeConsola(clase, titulo, lineas, cierre = "") {
    salida.replaceChildren(crearSeccionConsola(clase, titulo, lineas, cierre));
    salida.scrollTop = 0;
    actualizarEstadoLimpiar();
}

function actualizarResultadoSintactico(resultado, texto = "") {
    const hayErrores = Boolean(
        resultado?.erroresLexicos?.length || resultado?.erroresSintacticos?.length
    );
    resultadoSintactico = hayErrores ? null : resultado;
    codigoVista.textContent = texto;
    botonArbol.disabled = !resultadoSintactico?.arbol;
    botonDerivacion.disabled = !resultadoSintactico?.derivaciones?.length;
}

function actualizarNumerosDeLinea() {
    const total = editor.value.split("\n").length;
    numerosDeLinea.textContent = Array.from({ length: total }, (_, indice) => indice + 1).join("\n");
    numerosDeLinea.scrollTop = editor.scrollTop;
    actualizarEstadoLimpiar();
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
        mostrarMensajeConsola("console-section-info", "", ["Escribe código en el editor para analizarlo."]);
        editor.focus();
        return;
    }

    const solicitud = new AbortController();
    solicitudActual = solicitud;
    ejecutar.disabled = true;
    mostrarMensajeConsola("console-section-info", "", ["Analizando…"]);

    try {
        const resultado = await analizarCodigo(texto, solicitud.signal);
        if (solicitud.signal.aborted) return;

        const {
            tokens,
            erroresLexicos,
            erroresSintacticos,
            erroresSemanticos = [],
            resultadosSemanticos = [],
            derivaciones
        } = resultado;

        for (const { tipo, texto: lexema } of tokens) {
            const fila = tabla.insertRow();
            fila.insertCell().textContent = tipo;
            fila.insertCell().textContent = lexema;
        }

        const secciones = [];
        if (erroresLexicos.length) {
            secciones.push(
                crearSeccionConsola(
                    "console-section-lexical",
                    "--- ERRORES LÉXICOS ENCONTRADOS ---",
                    erroresLexicos
                )
            );
        }
        if (erroresSintacticos.length) {
            secciones.push(
                crearSeccionConsola(
                    "console-section-syntax",
                    "--- ERRORES SINTÁCTICOS ENCONTRADOS ---",
                    erroresSintacticos,
                    "Análisis sintáctico finalizado con errores."
                )
            );
        }

        if (secciones.length) {
            salida.replaceChildren(...secciones);
        } else if (erroresSemanticos.length) {
            salida.replaceChildren(
                crearSeccionConsola(
                    "console-section-semantic",
                    "--- ERRORES SEMÁNTICOS ENCONTRADOS ---",
                    erroresSemanticos,
                    "Análisis finalizado con errores en la lógica química."
                )
            );
        } else {
            const totalSentencias = derivaciones.length;
            const etiquetaSentencias = totalSentencias === 1 ? "instrucción" : "instrucciones";
            const seccionExito = crearSeccionConsola(
                "console-section-success",
                "Análisis completado con éxito.",
                [
                    "La estructura y la química son correctas.",
                    `Tokens encontrados: ${tokens.length} · Sentencias analizadas: ${totalSentencias} ${etiquetaSentencias}.`
                ]
            );
            for (const item of resultadosSemanticos) {
                seccionExito.append(crearTarjetaResultadoSemantico(item));
            }
            salida.replaceChildren(seccionExito);
        }

        salida.scrollTop = 0;
        actualizarResultadoSintactico(resultado, texto);
        actualizarEstadoLimpiar();
    } catch (error) {
        if (!solicitud.signal.aborted) {
            mostrarMensajeConsola("console-section-lexical", "Error de conexión", [
                `No se pudo ejecutar el análisis. ${error.message}`
            ]);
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
    salida.replaceChildren();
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
    if (!resultadoSintactico?.arbol) return;
    const arbol = document.createElement("ul");
    arbol.className = "syntax-tree";
    arbol.append(crearNodoSintactico(resultadoSintactico.arbol));
    tituloVista.textContent = "Árbol sintáctico";
    vistaSintactica.classList.add("syntax-preview-tree");
    contenidoVista.replaceChildren(arbol);
    vistaSintactica.showModal();
    contenidoVista.scrollTop = 0;
    contenidoVista.scrollLeft = 0;
});

botonDerivacion.addEventListener("click", () => {
    if (!resultadoSintactico?.derivaciones?.length) return;
    const grupos = resultadoSintactico.derivaciones.map(({ titulo, pasos }) => {
        const seccion = document.createElement("section");
        seccion.className = "syntax-derivation-group";

        const encabezado = document.createElement("h3");
        encabezado.className = "syntax-derivation-title";
        encabezado.textContent = titulo;
        seccion.append(encabezado);

        const lista = document.createElement("ol");
        lista.className = "syntax-steps";
        for (const regla of pasos) {
            const paso = document.createElement("li");
            const produccion = document.createElement("code");
            produccion.textContent = regla;
            paso.append(produccion);
            lista.append(paso);
        }
        seccion.append(lista);
        return seccion;
    });

    tituloVista.textContent = "Derivación";
    vistaSintactica.classList.remove("syntax-preview-tree");
    contenidoVista.replaceChildren(...grupos);
    vistaSintactica.showModal();
    contenidoVista.scrollTop = 0;
});

vistaSintactica.addEventListener("click", (evento) => {
    if (evento.target === vistaSintactica) {
        vistaSintactica.close();
    }
});
