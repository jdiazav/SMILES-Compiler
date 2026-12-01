package smiles.semantic;

import smiles.graph.MolecularGraph;
import smiles.graph.MolecularGraph.Atom;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Analizador Semántico Molecular (Fase 4).
 *
 * Trabaja sobre el {@link MolecularGraph} que produce el GraphBuilder y aplica las
 * validaciones de consistencia química que la gramática no puede capturar:
 *
 * <ol>
 *   <li>Grafo no vacío.</li>
 *   <li>Conectividad: la molécula debe ser un único componente conexo.</li>
 *   <li>Valencias máximas por elemento (C=4, O=2, N=3).</li>
 *   <li>Cálculo de hidrógenos implícitos: H = Valencia_máxima - Σ_órdenes_de_enlace.</li>
 * </ol>
 *
 * Las firmas públicas de esta clase ({@code validate}, {@code AnalysisResult},
 * {@code SemanticException}) son el contrato que ya consume {@code smiles.Main}.
 */
public final class SemanticAnalyzer {

    /**
     * Excepción lanzada cuando ocurre un error semántico o de valencia química.
     */
    public static class SemanticException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        public SemanticException(String message) {
            super(message);
        }
    }

    /**
     * Resultado del análisis semántico: mapa de hidrógenos implícitos por índice de átomo
     * (clave = índice base 0, igual que en el grafo).
     */
    public static final class AnalysisResult {

        private final Map<Integer, Integer> implicitHydrogens;

        public AnalysisResult(Map<Integer, Integer> implicitHydrogens) {
            // LinkedHashMap para conservar el orden por índice de átomo al iterar.
            this.implicitHydrogens =
                    Collections.unmodifiableMap(new LinkedHashMap<>(implicitHydrogens));
        }

        /**
         * Mapa completo atomIndex -> cantidad de hidrógenos implícitos.
         */
        public Map<Integer, Integer> getImplicitHydrogens() {
            return implicitHydrogens;
        }

        /**
         * Hidrógenos implícitos para un átomo concreto (0 si no aparece).
         */
        public int getImplicitHydrogensForAtom(int atomIndex) {
            return implicitHydrogens.getOrDefault(atomIndex, 0);
        }
    }

    private SemanticAnalyzer() {
        // Clase de utilidad no instanciable
    }

    /**
     * Ejecuta todas las validaciones semánticas sobre el grafo molecular.
     *
     * @param graph grafo generado por el GraphBuilder
     * @return AnalysisResult con los hidrógenos implícitos calculados
     * @throws SemanticException si la molécula viola conectividad o valencias
     */
    public static AnalysisResult validate(MolecularGraph graph) {
        if (graph == null || graph.atoms() == null || graph.atoms().isEmpty()) {
            throw new SemanticException("Error semántico: el grafo molecular está vacío o es nulo.");
        }

        checkConnectivity(graph);
        Map<Integer, Integer> implicitHydrogens = checkValencesAndComputeHydrogens(graph);
        return new AnalysisResult(implicitHydrogens);
    }

    /**
     * Verifica que todos los átomos formen un único componente conexo (BFS desde el átomo 0).
     */
    private static void checkConnectivity(MolecularGraph graph) {
        int totalAtoms = graph.atoms().size();
        if (totalAtoms <= 1) {
            return;
        }

        Set<Integer> visited = new HashSet<>();
        Queue<Integer> queue = new ArrayDeque<>();
        queue.add(0);
        visited.add(0);

        while (!queue.isEmpty()) {
            int current = queue.poll();
            for (int neighbor : graph.neighbors(current)) {
                if (visited.add(neighbor)) {
                    queue.add(neighbor);
                }
            }
        }

        if (visited.size() != totalAtoms) {
            throw new SemanticException(String.format(
                    "Error semántico: la estructura molecular es desconexa. "
                            + "Se conectaron %d átomos de un total de %d.",
                    visited.size(), totalAtoms));
        }
    }

    /**
     * Valencia máxima permitida para el subconjunto soportado (C, O, N).
     */
    public static int getMaxValence(String element) {
        if (element == null) {
            throw new SemanticException("Error semántico: elemento nulo en el grafo.");
        }
        return switch (element.trim().toUpperCase()) {
            case "C" -> 4;
            case "O" -> 2;
            case "N" -> 3;
            default -> throw new SemanticException(
                    "Error semántico: elemento '" + element + "' no soportado (solo C, O y N).");
        };
    }

    /**
     * Comprueba que ningún átomo exceda su valencia máxima y calcula los hidrógenos implícitos.
     */
    private static Map<Integer, Integer> checkValencesAndComputeHydrogens(MolecularGraph graph) {
        Map<Integer, Integer> implicitHydrogens = new LinkedHashMap<>();
        List<Atom> atoms = graph.atoms();

        for (Atom atom : atoms) {
            int index = atom.index();
            String element = atom.element();
            int bondOrderSum = graph.bondOrderSum(index);
            int maxValence = getMaxValence(element);

            if (bondOrderSum > maxValence) {
                throw new SemanticException(String.format(
                        "Error semántico: exceso de valencia en el átomo '%s' (columna %d). "
                                + "Σ de órdenes de enlace: %d, valencia máxima permitida: %d.",
                        element, atom.position() + 1, bondOrderSum, maxValence));
            }

            implicitHydrogens.put(index, maxValence - bondOrderSum);
        }

        return implicitHydrogens;
    }
}
