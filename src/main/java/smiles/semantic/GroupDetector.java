package smiles.semantic;

import smiles.ast.Ast.BondOrder;
import smiles.graph.MolecularGraph;
import smiles.graph.MolecularGraph.Atom;
import smiles.graph.MolecularGraph.Bond;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Reconocedor de Grupos Funcionales y Generador del Contrato de Joback.
 */
public final class GroupDetector {

    private GroupDetector() {
        // Clase de utilidad no instanciable
    }

    /**
     * @throws SemanticAnalyzer.SemanticException Si la molécula contiene grupos o enlaces no soportados por Joback.
     */
    public static GroupResult detect(MolecularGraph graph, SemanticAnalyzer.AnalysisResult analysisResult) {
        if (graph == null || analysisResult == null) {
            throw new SemanticAnalyzer.SemanticException("Error Semántico: El grafo o el resultado semántico es nulo.");
        }

        // 1. Validar que no existan enlaces triples (#) en la molécula
        validateNoTripleBonds(graph);

        Map<JobackGroup, Integer> groupCounts = new EnumMap<>(JobackGroup.class);
        List<Atom> atoms = graph.getAtoms();
        boolean[] processedAtoms = new boolean[atoms.size()];

        // 2. Clasificar átomos
        for (int i = 0; i < atoms.size(); i++) {
            Atom atom = atoms.get(i);
            String symbol = atom.getSymbol().toUpperCase();
            int hImplicit = analysisResult.getImplicitHydrogensForAtom(i);

            boolean recognized = false;
            switch (symbol) {
                case "C":
                    recognized = classifyCarbon(graph, i, hImplicit, groupCounts, processedAtoms);
                    break;

                case "O":
                    recognized = classifyOxygen(graph, i, hImplicit, groupCounts, processedAtoms);
                    break;

                case "N":
                    recognized = classifyNitrogen(graph, i, hImplicit, groupCounts, processedAtoms);
                    break;

                default:
                    // Elementos como F, Cl, Br, I, S, etc., no soportados en este alcance
                    throw new SemanticAnalyzer.SemanticException(
                        String.format("Grupo funcional no soportado para estimación por Joback: Elemento '%s' no implementado.", symbol)
                    );
            }

            if (!recognized && !processedAtoms[i]) {
                throw new SemanticAnalyzer.SemanticException(
                    String.format("Grupo funcional no soportado para estimación por Joback: Átomo '%s' (Índice %d) con patrón de enlaces no reconocido.", symbol, i)
                );
            }
        }

        return new GroupResult(groupCounts);
    }

    /**
     * Valida que no haya enlaces triples en la molécula.
     */
    private static void validateNoTripleBonds(MolecularGraph graph) {
        for (Atom atom : graph.getAtoms()) {
            for (Bond b : graph.getBonds(atom.getIndex())) {
                if (b.getOrder() == BondOrder.TRIPLE || Math.abs(b.getWeight() - 3.0) < 0.001) {
                    throw new SemanticAnalyzer.SemanticException(
                        "Grupo funcional no soportado para estimación por Joback: Se detectó un enlace triple '#'."
                    );
                }
            }
        }
    }

    private static boolean classifyCarbon(MolecularGraph graph, int atomIndex, int hImplicit, 
                                          Map<JobackGroup, Integer> groupCounts, boolean[] processedAtoms) {
        List<Bond> bonds = graph.getBonds(atomIndex);

        // A. Verificar si es un Carbono Carbonílico (>C=O)
        for (Bond b : bonds) {
            if (isDoubleBond(b)) {
                Atom neighbor = b.getOtherAtom(atomIndex);
                if ("O".equalsIgnoreCase(neighbor.getSymbol())) {
                    incrementGroup(groupCounts, JobackGroup.C_DOUBLE_O);
                    processedAtoms[atomIndex] = true;
                    processedAtoms[neighbor.getIndex()] = true; // Marcar el oxígeno del carbonilo
                    return true;
                }
            }
        }

        // B. Si solo tiene enlaces simples
        if (allSingleBonds(bonds)) {
            switch (hImplicit) {
                case 3:
                    incrementGroup(groupCounts, JobackGroup.CH3);
                    processedAtoms[atomIndex] = true;
                    return true;
                case 2:
                    incrementGroup(groupCounts, JobackGroup.CH2);
                    processedAtoms[atomIndex] = true;
                    return true;
                case 1:
                    incrementGroup(groupCounts, JobackGroup.CH);
                    processedAtoms[atomIndex] = true;
                    return true;
                case 0:
                    incrementGroup(groupCounts, JobackGroup.C_QUAT);
                    processedAtoms[atomIndex] = true;
                    return true;
                default:
                    return false;
            }
        }

        return false;
    }

    private static boolean classifyOxygen(MolecularGraph graph, int atomIndex, int hImplicit, 
                                          Map<JobackGroup, Integer> groupCounts, boolean[] processedAtoms) {
        // Si ya fue procesado como parte del grupo >C=O
        if (processedAtoms[atomIndex]) {
            return true;
        }

        List<Bond> bonds = graph.getBonds(atomIndex);

        // Si es un alcohol / hidroxilo (-OH)
        if (hImplicit == 1 && allSingleBonds(bonds)) {
            incrementGroup(groupCounts, JobackGroup.OH);
            processedAtoms[atomIndex] = true;
            return true;
        }

        return false;
    }

    private static boolean classifyNitrogen(MolecularGraph graph, int atomIndex, int hImplicit, 
                                            Map<JobackGroup, Integer> groupCounts, boolean[] processedAtoms) {
        List<Bond> bonds = graph.getBonds(atomIndex);

        if (allSingleBonds(bonds)) {
            switch (hImplicit) {
                case 2:
                    incrementGroup(groupCounts, JobackGroup.NH2);
                    processedAtoms[atomIndex] = true;
                    return true;
                case 1:
                    incrementGroup(groupCounts, JobackGroup.NH);
                    processedAtoms[atomIndex] = true;
                    return true;
                case 0:
                    incrementGroup(groupCounts, JobackGroup.N_TERT);
                    processedAtoms[atomIndex] = true;
                    return true;
                default:
                    return false;
            }
        }
        return false;
    }

    private static boolean isDoubleBond(Bond bond) {
        return bond.getOrder() == BondOrder.DOUBLE || Math.abs(bond.getWeight() - 2.0) < 0.001;
    }

    private static boolean allSingleBonds(List<Bond> bonds) {
        for (Bond b : bonds) {
            if (b.getOrder() != BondOrder.SINGLE && Math.abs(b.getWeight() - 1.0) > 0.001) {
                return false;
            }
        }
        return true;
    }

    private static void incrementGroup(Map<JobackGroup, Integer> counts, JobackGroup group) {
        counts.put(group, counts.getOrDefault(group, 0) + 1);
    }
}
