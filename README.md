# Compilador SMILES – Estimación de temperatura de ebullición (Joback)

Proyecto final de Compiladores 2026-2.

Compilador de un subconjunto del lenguaje SMILES. Lee una cadena SMILES, la analiza
(léxico y sintaxis), construye un árbol de sintaxis abstracta (AST), lo transforma en
un grafo molecular, valida la estructura y estima la temperatura de ebullición con el
método de contribución de grupos de Joback:

```
Tb = 198.2 + Σ Ni · Cb,i   [K]
```

## Subconjunto soportado

- Átomos alifáticos: `C`, `O`, `N`
- Enlaces simples (`-` o implícito) y dobles (`=`)
- Ramificaciones con paréntesis: `CC(=O)C`

La gramática está en [`docs/gramatica.md`](docs/gramatica.md).

## Requisitos

- JDK 17 o superior
- Maven 3.8 o superior

## Compilar

```bash
mvn package
```

## Cómo usar

Primero compila el proyecto con `mvn package` (ver arriba). Luego hay dos formas de usar
el compilador.

**1. Con la molécula como argumento** (procesa una molécula y termina):

```bash
java -jar target/smiles-compiler.jar "CC(=O)C"
```

El SMILES debe ir entre comillas porque `(`, `)` y `=` tienen significado en la shell.

**2. En modo interactivo** (sin argumentos): pide moléculas por teclado una tras otra y
las compila; escribe `salir` (o pulsa Ctrl+D) para terminar:

```bash
java -jar target/smiles-compiler.jar
```

```
SMILES> CCO
...
SMILES> CC(=O)C
...
SMILES> salir
```

### Ejemplo de ejecución

Al ejecutar `java -jar target/smiles-compiler.jar "CCO"` (etanol), la salida completa de
las seis fases es:

```
Entrada SMILES: CCO
== Fase 1: análisis léxico ==
#    Tipo     Lexema  Columna
1    ATOM     C       1
2    ATOM     C       2
3    ATOM     O       3
4    EOF              4
Secuencia: ATOM(C) ATOM(C) ATOM(O) EOF
== Fase 2: análisis sintáctico ==
Sintaxis correcta. AST construido:
Molecule
└── Chain
    ├── BranchedAtom
    │   └── Atom C  [col 1]
    ├── Link
    │   ├── Bond SINGLE (implícito)
    │   └── BranchedAtom
    │       └── Atom C  [col 2]
    └── Link
        ├── Bond SINGLE (implícito)
        └── BranchedAtom
            └── Atom O  [col 3]
== Fase 3: grafo molecular ==
3 átomos, 2 enlaces
Átomos (nodos):
Átomo  Elemento  Columna  Grado  Σ órdenes   Vecinos
C1     C         1        1      1           C2
C2     C         2        2      2           C1, O3
O3     O         3        1      1           C2
Enlaces (aristas):
#    Orden    Átomos
1    SINGLE   C1 - C2
2    SINGLE   C2 - O3
== Fase 4: análisis semántico molecular ==
Estructura semánticamente válida.
Cálculo de Hidrógenos Implícitos (H_implícitos = Valencia_Máx - Σ_órdenes):
  - Átomo 1: 3 H implícito(s)
  - Átomo 2: 2 H implícito(s)
  - Átomo 3: 1 H implícito(s)
== Fase 5: identificación de grupos funcionales (Joback) ==
--- Resumen de Grupos Funcionales (Joback) ---
  - -CH3 (Metilo)             : 1
  - -CH2- (Metileno)          : 1
  - -OH (Hidroxilo (Alcohol)) : 1
 Total de grupos identificados: 3
== Fase 6: estimación de la temperatura de ebullición (Joback) ==
Tb = 198.2 + Σ (Ni · Cb,i)  [K]
Grupo                      Ni   Cb,i (K)   Ni·Cb,i (K)
-CH3                       1    23.58      23.58
-CH2-                      1    22.88      22.88
-OH                        1    92.88      92.88
  --------------------------------------------------
Término base                               198.20
Σ contribuciones                           139.34
Temperatura de ebullición estimada: Tb = 337.54 K
```

Si la molécula es inválida, el compilador indica la fase y la columna del error; por
ejemplo, `java -jar target/smiles-compiler.jar "CCX"` produce
`Error léxico en la columna 3: carácter no reconocido 'X'`.

Fases implementadas:

- Análisis léxico (Fase 1): muestra la tabla de tokens o el error léxico con la columna señalada.
- Análisis sintáctico (Fase 2): muestra el AST como árbol o el error sintáctico con la columna
  señalada.
- Grafo molecular (Fase 3): transforma el AST en un grafo (átomos = nodos, enlaces = aristas)
  y muestra la tabla de átomos y la de enlaces.
- Análisis semántico (Fase 4): valida conectividad y valencias, y calcula los hidrógenos
  implícitos de cada átomo.
- Grupos funcionales (Fase 5): identifica y cuenta los grupos de Joback presentes.
- Estimación de temperatura de ebullición (Fase 6): suma las contribuciones de Joback
  y muestra la Tb estimada en Kelvin, con el desglose por grupo.

Ejemplo de AST para `CC(=O)C`:

```
Molecule
└── Chain
    ├── BranchedAtom
    │   └── Atom C  [col 1]
    ├── Link
    │   ├── Bond SINGLE (implícito)
    │   └── BranchedAtom
    │       ├── Atom C  [col 2]
    │       └── Branch
    │           ├── Bond DOUBLE '='  [col 4]
    │           └── Chain
    │               └── BranchedAtom
    │                   └── Atom O  [col 5]
    └── Link
        ├── Bond SINGLE (implícito)
        └── BranchedAtom
            └── Atom C  [col 7]
```

Grafo molecular para `CC(=O)C`:

```
4 átomos, 3 enlaces

Átomos (nodos):
Átomo  Elemento  Columna  Grado  Σ órdenes   Vecinos
C1     C         1        1      1           C2
C2     C         2        3      4           C1, O3, C4
O3     O         5        1      2           C2
C4     C         7        1      1           C2

Enlaces (aristas):
#    Orden    Átomos
1    SINGLE   C1 - C2
2    DOUBLE   C2 = O3
3    SINGLE   C2 - C4
```

`Grado` es el número de átomos vecinos y `Σ órdenes` la suma de los órdenes de sus
enlaces (simple = 1, doble = 2). El grafo no valida valencias: `C=O=C` produce un
oxígeno con `Σ órdenes = 4`, que el análisis semántico debe rechazar.

### Uso del grafo en las fases siguientes

El análisis semántico, los grupos funcionales y Joback trabajan sobre
`smiles.graph.MolecularGraph`, no sobre el AST:

```java
MolecularGraph g = GraphBuilder.build(ast);
for (MolecularGraph.Atom a : g.atoms()) {
    g.neighbors(a.index());     // índices de los átomos vecinos
    g.degree(a.index());        // número de vecinos
    g.bondOrderSum(a.index());  // suma de órdenes de enlace
    g.bondsOf(a.index());       // enlaces del átomo (MolecularGraph.Bond)
}
```

## Análisis semántico (Fase 4)

Sobre el grafo molecular, `smiles.semantic.SemanticAnalyzer` aplica las reglas químicas
que la gramática no puede verificar:

- **Conectividad:** la molécula debe ser un único componente conexo (recorrido BFS desde
  el primer átomo). Si quedan átomos sueltos, lanza un error semántico.
- **Valencias máximas:** C = 4, O = 2, N = 3. Si la suma de órdenes de enlace de un átomo
  supera su valencia máxima, lanza un error con el elemento y la columna. Así, `C=O=C`
  (oxígeno con Σ órdenes = 4) y `C(C)(C)(C)(C)C` (carbono con 5 enlaces) se rechazan aquí.
- **Hidrógenos implícitos:** `H = Valencia_máxima − Σ_órdenes_de_enlace`. Por ejemplo, en
  `CCO` el resultado es C = 3 H, C = 2 H, O = 1 H.

El resultado (`AnalysisResult`) guarda el mapa `índice de átomo → hidrógenos implícitos`,
que consume la Fase 5.

## Grupos funcionales de Joback (Fase 5)

`smiles.semantic.GroupDetector` clasifica cada átomo en un grupo del método de Joback a
partir de sus hidrógenos implícitos y su patrón de enlaces. Los enlaces triples no se
validan aquí: el lexer ya rechaza `#`.

| Grupo | Código | Regla de reconocimiento |
|-------|--------|-------------------------|
| Metilo | `-CH3` | Carbono con enlaces simples y 3 H (el metano `C`, con 4 H, se cuenta como un `-CH3`) |
| Metileno | `-CH2-` | Carbono con enlaces simples y 2 H |
| Metino | `>CH-` | Carbono con enlaces simples y 1 H |
| Carbono cuaternario | `>C<` | Carbono con enlaces simples y 0 H |
| Carbonilo / cetona | `>C=O` | Carbono con un doble enlace a oxígeno (consume ese O) |
| Hidroxilo | `-OH` | Oxígeno con enlaces simples y 1 H |
| Amina primaria | `-NH2` | Nitrógeno con enlaces simples y 2 H |
| Amina secundaria | `>NH` | Nitrógeno con enlaces simples y 1 H |
| Amina terciaria | `>N-` | Nitrógeno con enlaces simples y 0 H |

Un átomo con un patrón no soportado por Joback produce un error semántico.

## Estimación de la temperatura de ebullición (Fase 6)

`smiles.semantic.JobackEstimator` aplica el método de contribución de grupos de Joback:

```
Tb = 198.2 + Σ Ni · Cb,i   [K]
```

donde `Ni` es el número de apariciones del grupo `i` y `Cb,i` su contribución (K). Las
contribuciones usadas son las de la tabla original de Joback y Reid (1987):

| Grupo | `-CH3` | `-CH2-` | `>CH-` | `>C<` | `-OH` | `>C=O` | `-NH2` | `>NH` | `>N-` |
|-------|-------:|--------:|-------:|------:|------:|-------:|-------:|------:|------:|
| Cb,i (K) | 23.58 | 22.88 | 21.74 | 18.25 | 92.88 | 76.75 | 73.23 | 50.17 | 11.74 |

El cálculo de Tb se muestra tanto al ejecutar `java -jar ...` (última fase de la salida)
como en la suite de pruebas `MolecularTestMatrix`.

## Estructura del proyecto

```
src/main/java/smiles/
├── Main.java        Orquesta las fases 1 a 5 desde la línea de comandos.
├── lexer/           Fase 1 – análisis léxico (Lexer: SMILES → tokens).
├── parser/          Fase 2 – parser descendente recursivo LL(1) (tokens → AST).
├── ast/             Definición del AST (Ast) y su impresión en árbol (AstPrinter).
├── graph/           Fase 3 – grafo molecular (MolecularGraph) y su construcción (GraphBuilder).
├── semantic/        Fases 4-6 – análisis semántico (SemanticAnalyzer), detección de
│                    grupos (GroupDetector, GroupResult, JobackGroup) y motor de
│                    Joback (JobackEstimator).
└── test/            Suite de pruebas integradora (MolecularTestMatrix).
```

## Flujo del programa

Las seis fases se encadenan así:

```
SMILES
  → Fase 1  Lexer.tokenize()            → lista de tokens
  → Fase 2  Parser.parse()              → Molecule (AST)
  → Fase 3  GraphBuilder.build(ast)     → MolecularGraph
  → Fase 4  SemanticAnalyzer.validate() → AnalysisResult (H implícitos)
  → Fase 5  GroupDetector.detect()      → GroupResult (Ni por grupo)
  → Fase 6  JobackEstimator.estimateTb()→ Tb [K]
```

Un fallo en cualquier fase detiene el pipeline: las fases 1 y 2 lanzan errores léxicos o
sintácticos (con la columna señalada) y las fases 4 y 5 lanzan errores semánticos.

## Ejemplos prácticos

**Etanol `CCO`:**

- Tokens: `ATOM(C) ATOM(C) ATOM(O) EOF`
- Grafo: C1–C2–O3 (todos enlaces simples)
- Hidrógenos implícitos: C1 = 3, C2 = 2, O3 = 1
- Grupos: `-CH3` ×1, `-CH2-` ×1, `-OH` ×1
- Tb = 198.2 + 23.58 + 22.88 + 92.88 = **337.54 K**

**Acetona `CC(=O)C`:**

- Grafo: C1–C2, C2=O3, C2–C4
- Hidrógenos implícitos: C1 = 3, C2 = 0, O3 = 0, C4 = 3
- Grupos: `-CH3` ×2, `>C=O` ×1
- Tb = 198.2 + 2·23.58 + 76.75 = **322.11 K**

## Pruebas

La suite integradora recorre el pipeline completo (fases 1 a 6) sobre las moléculas de la
Tabla 2 y sobre casos de error, e imprime un resumen PASS/FAIL. Para ejecutarla:

```bash
mvn package    # o compilar las fuentes a un directorio de clases
java -cp target/classes smiles.test.MolecularTestMatrix
```

Verifica, para cada molécula válida, los grupos detectados y la Tb estimada, y comprueba
que los casos inválidos fallen en la fase correcta: `C=O=C` y `C(C)(C)(C)(C)C` en el
análisis semántico (valencia), y `C#C` y `CCl` en el análisis léxico.

## Equipo

- Juan Diego Diaz Avila 
- Laura Valentina Diaz Velandia
- Daniela Peñaranda Jaime

## Referencias

- Weininger, D. (1988). SMILES, a chemical language and information system. 1.
  Introduction to methodology and encoding rules. *J. Chem. Inf. Comput. Sci.*, 28(1),
  31–36. https://pubs.acs.org/jcisd8/article-abstract/28/1/31/1046122/SMILES-a-chemical-language-and-information-system?redirectedFrom=fulltext
- OpenSMILES Specification. https://opensmiles.org/opensmiles
- Apodaca, R. (2020). SMILES Formal Grammar Revisited. Depth-First.
  https://depth-first.com/articles/2020/12/21/smiles-formal-grammar-revisited/
- Joback, K. G., & Reid, R. C. (1987). Estimation of pure-component properties from
  group-contributions. *Chemical Engineering Communications*, 57(1–6), 233–243.
  https://www.tandfonline.com/doi/abs/10.1080/00986448708960487
- Aho, A. V., Lam, M. S., Sethi, R., & Ullman, J. D. (2006). *Compilers: Principles,
  Techniques, and Tools* (2.ª ed.). Addison-Wesley. Secciones 3.3–3.4 (especificación y
  reconocimiento de tokens), 4.4.2 (FIRST y FOLLOW), 4.4.3 (LL(1)) y 5.3.1
  (construcción de árboles sintácticos).
- Gamma, E., Helm, R., Johnson, R., & Vlissides, J. (1994). *Design Patterns: Elements
  of Reusable Object-Oriented Software*. Addison-Wesley. (Patrón Visitor del AST.)
- Rodríguez, A. Presentaciones del curso de Compiladores, Universidad Nacional de
  Colombia: *Lexical Specifications*, *Error handling*, *Abstract Syntax Trees and
  Recursive Descent Parsing* y *Predictive Parsing* (FIRST, FOLLOW y tablas LL(1)).
