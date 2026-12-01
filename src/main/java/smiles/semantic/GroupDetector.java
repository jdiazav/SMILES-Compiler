package smiles.semantic;

import smiles.ast.Ast.BondOrder;
import smiles.graph.MolecularGraph;
import smiles.graph.MolecularGraph.Atom;
import smiles.graph.MolecularGraph.Bond;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Reconocedor de grupos funcionales de Joback (Fase 5).
 *
 * Clasifica cada átomo del grafo en uno de los grupos de {@link JobackGroup} usando
 * el número de hidrógenos implícitos (calculado en la Fase 4) y el patrón de enlaces.
 * Los enlaces triples no necesitan validarse aquí: el lexer ya rechaza '#'.
 */
public final class GroupDetector {

    private GroupDetector() {
        // Clase de utilidad no instanciable
    }

    /**
     * Detecta y cuenta los grupos funcionales de Joback de la molécula.
     *
     * @throws SemanticAnalyzer.SemanticException si algún átomo presenta un patrón de
     *         enlaces no soportado por el método de Joback en este subconjunto.
     */
    public static GroupResult detect(MolecularGraph graph, SemanticAnalyzer.AnalysisResult analysisResult) {
        if (graph == null || analysisResult == null) {
            throw new SemanticAnalyzer.SemanticException(
                    "Error semántico: el grafo o el resultado del análisis es nulo.");
        }

        Map<JobackGroup, Integer> groupCounts = new EnumMap<>(JobackGroup.class);
        List<Atom> atoms = graph.atoms();
        boolean[] processed = new boolean[atoms.size()];

        for (Atom atom : atoms) {
            int i = atom.index();
            String element = atom.element().toUpperCase();
            int hImplicit = analysisResult.getImplicitHydrogensForAtom(i);

            boolean recognized = switch (element) {
                case "C" -> classifyCarbon(graph, i, hImplicit, groupCounts, processed);
                case "O" -> classifyOxygen(graph, i, hImplicit, groupCounts, processed);
                case "N" -> classifyNitrogen(graph, i, hImplicit, groupCounts, processed);
                default -> throw new SemanticAnalyzer.SemanticException(String.format(
                        "Grupo no soportado por Joback: elemento '%s' no implementado.", element));
            };

            if (!recognized && !processed[i]) {
                throw new SemanticAnalyzer.SemanticException(String.format(
                        "Grupo no soportado por Joback: átomo '%s' (columna %d) "
                                + "con un patrón de enlaces no reconocido.",
                        element, atom.position() + 1));
            }
        }

        return new GroupResult(groupCounts);
    }

    private static boolean classifyCarbon(MolecularGraph graph, int index, int hImplicit,
                                          Map<JobackGroup, Integer> groupCounts, boolean[] processed) {
        List<Bond> bonds = graph.bondsOf(index);

        // A. Carbono carbonílico: doble enlace C=O
        for (Bond b : bonds) {
            if (b.order() == BondOrder.DOUBLE) {
                Atom neighbor = graph.atom(b.other(index));
                if ("O".equalsIgnoreCase(neighbor.element())) {
                    increment(groupCounts, JobackGroup.C_DOUBLE_O);
                    processed[index] = true;
                    processed[neighbor.index()] = true; // el O queda consumido por el carbonilo
                    return true;
                }
            }
        }

        // B. Carbono con solo enlaces simples: se clasifica por hidrógenos implícitos.
        // El metano (CH4, 4 H) se trata como un único grupo -CH3, ya que el método de
        // Joback no define un grupo propio para CH4.
        if (allSingleBonds(bonds)) {
            JobackGroup group = switch (hImplicit) {
                case 4, 3 -> JobackGroup.CH3;
                case 2 -> JobackGroup.CH2;
                case 1 -> JobackGroup.CH;
                case 0 -> JobackGroup.C_QUAT;
                default -> null;
            };
            if (group != null) {
                increment(groupCounts, group);
                processed[index] = true;
                return true;
            }
        }

        return false;
    }

    private static boolean classifyOxygen(MolecularGraph graph, int index, int hImplicit,
                                          Map<JobackGroup, Integer> groupCounts, boolean[] processed) {
        // Ya consumido como parte de un carbonilo >C=O
        if (processed[index]) {
            return true;
        }

        // Hidroxilo -OH: un H implícito y solo enlaces simples
        if (hImplicit == 1 && allSingleBonds(graph.bondsOf(index))) {
            increment(groupCounts, JobackGroup.OH);
            processed[index] = true;
            return true;
        }

        return false;
    }

    private static boolean classifyNitrogen(MolecularGraph graph, int index, int hImplicit,
                                            Map<JobackGroup, Integer> groupCounts, boolean[] processed) {
        if (allSingleBonds(graph.bondsOf(index))) {
            JobackGroup group = switch (hImplicit) {
                case 2 -> JobackGroup.NH2;
                case 1 -> JobackGroup.NH;
                case 0 -> JobackGroup.N_TERT;
                default -> null;
            };
            if (group != null) {
                increment(groupCounts, group);
                processed[index] = true;
                return true;
            }
        }
        return false;
    }

    private static boolean allSingleBonds(List<Bond> bonds) {
        for (Bond b : bonds) {
            if (b.order() != BondOrder.SINGLE) {
                return false;
            }
        }
        return true;
    }

    private static void increment(Map<JobackGroup, Integer> counts, JobackGroup group) {
        counts.merge(group, 1, Integer::sum);
    }
}
