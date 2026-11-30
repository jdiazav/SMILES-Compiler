package smiles.semantic;

import smiles.ast.Ast.BondOrder;
import smiles.graph.MolecularGraph;
import smiles.graph.MolecularGraph.Atom;
import smiles.graph.MolecularGraph.Bond;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Reconocedor de Grupos Funcionales
 * 
 * Recorre el MolecularGraph e identifica la frecuencia de cada grupo funcional
 * de Joback utilizando los hidrógenos implícitos calculados por el SemanticAnalyzer
 * y la inspección de enlaces.
 */
public final class GroupDetector {

    private GroupDetector() {
        // Clase de utilidad no instanciable
    }

    /**
     * Detecta los grupos funcionales presentes en la molécula y retorna sus frecuencias.
     *
     * @param graph El grafo molecular.
     * @param analysisResult El resultado del análisis semántico (con hidrógenos implícitos).
     * @return Map<JobackGroup, Integer> Mapa con la frecuencia de cada grupo identificado.
     */
    public static Map<JobackGroup, Integer> detect(MolecularGraph graph, SemanticAnalyzer.AnalysisResult analysisResult) {
        Map<JobackGroup, Integer> groupCounts = new EnumMap<>(JobackGroup.class);
        List<Atom> atoms = graph.getAtoms();

        for (int i = 0; i < atoms.size(); i++) {
            Atom atom = atoms.get(i);
            String symbol = atom.getSymbol().toUpperCase();
            int hImplicit = analysisResult.getImplicitHydrogensForAtom(i);

            switch (symbol) {
                case "C":
                    classifyCarbon(graph, i, hImplicit, groupCounts);
                    break;

                case "O":
                    classifyOxygen(graph, i, hImplicit, groupCounts);
                    break;

                case "N":
                    classifyNitrogen(graph, i, hImplicit, groupCounts);
                    break;

                default:
                    // Otros elementos no mapeados a grupos de Joback
                    break;
            }
        }

        return groupCounts;
    }

    /**
     * Clasifica un átomo de Carbono.
     */
    private static void classifyCarbon(MolecularGraph graph, int atomIndex, int hImplicit, Map<JobackGroup, Integer> groupCounts) {
        List<Bond> bonds = graph.getBonds(atomIndex);

        // 1. Verificar si es un Carbono Carbonílico (>C=O)
        for (Bond b : bonds) {
            if (isDoubleBond(b)) {
                Atom neighbor = b.getOtherAtom(atomIndex);
                if ("O".equalsIgnoreCase(neighbor.getSymbol())) {
                    incrementGroup(groupCounts, JobackGroup.C_DOUBLE_O);
                    return; // Registrado como >C=O
                }
            }
        }

        // 2. Si solo tiene enlaces simples, clasificar por hidrógenos implícitos
        if (allSingleBonds(bonds)) {
            switch (hImplicit) {
                case 3:
                    incrementGroup(groupCounts, JobackGroup.CH3);
                    break;
                case 2:
                    incrementGroup(groupCounts, JobackGroup.CH2);
                    break;
                case 1:
                    incrementGroup(groupCounts, JobackGroup.CH);
                    break;
                case 0:
                    incrementGroup(groupCounts, JobackGroup.C_QUAT);
                    break;
                default:
                    break;
            }
        }
    }

    /**
     * Clasifica un átomo de Oxígeno.
     */
    private static void classifyOxygen(MolecularGraph graph, int atomIndex, int hImplicit, Map<JobackGroup, Integer> groupCounts) {
        List<Bond> bonds = graph.getBonds(atomIndex);

        // Si tiene un enlace doble con Carbono, el grupo >C=O ya fue contado en la clasificación del Carbono
        for (Bond b : bonds) {
            if (isDoubleBond(b)) {
                Atom neighbor = b.getOtherAtom(atomIndex);
                if ("C".equalsIgnoreCase(neighbor.getSymbol())) {
                    return;
                }
            }
        }

        // Si es un grupo hidroxilo (-OH)
        if (hImplicit == 1) {
            incrementGroup(groupCounts, JobackGroup.OH);
        }
    }

    /**
     * Clasifica un átomo de Nitrógeno.
     */
    private static void classifyNitrogen(MolecularGraph graph, int atomIndex, int hImplicit, Map<JobackGroup, Integer> groupCounts) {
        List<Bond> bonds = graph.getBonds(atomIndex);

        if (allSingleBonds(bonds)) {
            switch (hImplicit) {
                case 2:
                    incrementGroup(groupCounts, JobackGroup.NH2);
                    break;
                case 1:
                    incrementGroup(groupCounts, JobackGroup.NH);
                    break;
                case 0:
                    incrementGroup(groupCounts, JobackGroup.N_TERT);
                    break;
                default:
                    break;
            }
        }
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
