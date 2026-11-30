# Pruebas del analizador léxico

Se ejecutaron 7 pruebas con el código original. Todas dieron el resultado esperado.

- `ant run`: el ejemplo de `_pirita` terminó con `BUILD SUCCESSFUL`.
- `2H2`: distinguió el coeficiente del subíndice.
- `H2 + O2 -> H2O` con espacios al inicio y al final: reconoció los tokens sin errores.
- `Ca(OH)2`: reconoció los paréntesis y el subíndice final.
- `H2@`: detectó el símbolo inválido `@`.
- `_1`: detectó un identificador inválido.
- `Xx`: detectó un símbolo químico inexistente.