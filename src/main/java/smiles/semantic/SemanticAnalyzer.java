package smiles.semantic;

import smiles.graph.MolecularGraph;
import smiles.graph.MolecularGraph.Atom;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Analizador Semántico Molecular
 * 
 * Implementa las validaciones de consistencia química:
 * 1. Verificación de Conectividad (Un solo componente conexo).
 * 2. Comprobación de Valencias Máximas por átomo.
 * 3. Cálculo de Hidrógenos Implícitos (H_implícitos = Valencia_Máxima - bondOrderSum).
 */
public final class SemanticAnalyzer {

    /**
     * Excepción lanzada cuando ocurre un error semántico o de valencia química.
     */
    public static class SemanticException extends RuntimeException {
        public SemanticException(String message) {
            super(message);
        }
    }

    /**
     * Estructura contenedora del resultado del análisis semántico.
     * Almacena el mapa de hidrógenos implícitos por índice de átomo.
     */
    public static class AnalysisResult {
        private final Map<Integer, Integer> implicitHydrogens;

        public AnalysisResult(Map<Integer, Integer> implicitHydrogens) {
            this.implicitHydrogens = implicitHydrogens;
        }

        /**
         * Retorna el mapa completo atomIndex -> cantidad de hidrógenos implícitos.
         */
        public Map<Integer, Integer> getImplicitHydrogens() {
            return implicitHydrogens;
        }

        /**
         * Retorna la cantidad de hidrógenos implícitos para un átomo específico.
         */
        public int getImplicitHydrogensForAtom(int atomIndex) {
            return implicitHydrogens.getOrDefault(atomIndex, 0);
        }
    }

    private SemanticAnalyzer() {
        // Clase de utilidad no instanciable
    }

    /**
     * Método principal que ejecuta todas las validaciones semánticas.
     *
     * @param graph El grafo molecular generado por el GraphBuilder.
     * @return AnalysisResult con la información de hidrógenos implícitos calculada.
     * @throws SemanticException Si la molécula viola alguna regla de valencia o conectividad.
     */
    public static AnalysisResult validate(MolecularGraph graph) throws SemanticException {
        if (graph == null || graph.getAtoms() == null || graph.getAtoms().isEmpty()) {
            throw new SemanticException("Error Semántico: El grafo molecular está vacío o es nulo.");
        }

        // 1. Verificación de Conectividad Molecular (Grafo Conexo)
        checkConnectivity(graph);

        // 2. Verificación de Valencias y Cálculo de Hidrógenos Implícitos
        Map<Integer, Integer> implicitHydrogens = checkValencesAndComputeHydrogens(graph);

        return new AnalysisResult(implicitHydrogens);
    }

    /**
     * Verifica que toda la molécula esté en un solo componente conexo mediante un recorrido BFS.
     */
    private static void checkConnectivity(MolecularGraph graph) {
        List<Atom> atoms = graph.getAtoms();
        int totalAtoms = atoms.size();
        if (totalAtoms <= 1) {
            return;
        }

        Set<Integer> visited = new HashSet<>();
        Queue<Integer> queue = new LinkedList<>();

        // Iniciar BFS desde el primer átomo (índice 0)
        queue.add(0);
        visited.add(0);

        while (!queue.isEmpty()) {
            int current = queue.poll();
            for (Atom neighbor : graph.getNeighbors(current)) {
                int neighborIndex = neighbor.getIndex();
                if (!visited.contains(neighborIndex)) {
                    visited.add(neighborIndex);
                    queue.add(neighborIndex);
                }
            }
        }

        if (visited.size() != totalAtoms) {
            throw new SemanticException(
                String.format("Error Semántico: La estructura molecular es desconexa. " +
                              "Se encontraron %d átomos conectados de un total de %d.",
                              visited.size(), totalAtoms)
            );
        }
    }

    /**
     * Retorna la valencia máxima permitida según el símbolo químico del elemento.
     */
    public static int getMaxValence(String elementSymbol) {
        if (elementSymbol == null) {
            return 4;
        }
        
        String symbol = elementSymbol.trim().toUpperCase().replaceAll("[^A-Z]", "");

        switch (symbol) {
            case "C":
                return 4; // Carbono: Valencia máxima = 4
            case "O":
                return 2; // Oxígeno: Valencia máxima = 2
            case "N":
                return 3; // Nitrógeno: Valencia máxima = 3
            case "H":
                return 1; // Hidrógeno: Valencia máxima = 1
            case "S":
                return 2; // Azufre: Valencia básica = 2
            case "F":
            case "CL":
            case "BR":
            case "I":
                return 1; // Halógenos: Valencia máxima = 1
            default:
                return 4;
        }
    }

    /**
     * Valida que ningún átomo exceda su valencia máxima y calcula sus hidrógenos implícitos.
     */
    private static Map<Integer, Integer> checkValencesAndComputeHydrogens(MolecularGraph graph) {
        Map<Integer, Integer> implicitHydrogens = new HashMap<>();
        List<Atom> atoms = graph.getAtoms();

        for (int i = 0; i < atoms.size(); i++) {
            Atom atom = atoms.get(i);
            int atomIndex = atom.getIndex();
            String symbol = atom.getSymbol();

            // Calcular orden de enlace acumulado mediante bondOrderSum
            double bondOrderSum = graph.getBondOrderSum(atomIndex);
            int maxValence = getMaxValence(symbol);

            // Comprobación de valencia máxima
            if (bondOrderSum > maxValence) {
                throw new SemanticException(
                    String.format("Error Semántico: Exceso de valencia en el átomo '%s' (Índice %d). " +
                                  "Valencia ocupada: %.1f, Valencia máxima permitida: %d.",
                                  symbol, atomIndex, bondOrderSum, maxValence)
                );
            }

            // H_implícitos = Valencia_Máxima - bondOrderSum
            int hImplicit = (int) Math.round(maxValence - bondOrderSum);
            if (hImplicit < 0) {
                hImplicit = 0;
            }

            implicitHydrogens.put(atomIndex, hImplicit);
        }

        return implicitHydrogens;
    }
}
