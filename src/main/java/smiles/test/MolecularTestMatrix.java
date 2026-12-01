package smiles.test;

import smiles.ast.Ast.Molecule;
import smiles.graph.GraphBuilder;
import smiles.graph.MolecularGraph;
import smiles.lexer.Lexer;
import smiles.lexer.Lexer.LexicalException;
import smiles.parser.Parser;
import smiles.parser.Parser.ParseException;
import smiles.semantic.GroupDetector;
import smiles.semantic.GroupResult;
import smiles.semantic.JobackEstimator;
import smiles.semantic.JobackGroup;
import smiles.semantic.SemanticAnalyzer;
import smiles.semantic.SemanticAnalyzer.AnalysisResult;
import smiles.semantic.SemanticAnalyzer.SemanticException;

import java.util.EnumMap;
import java.util.Map;

/**
 * Suite de pruebas integradora del pipeline completo (Fases 1 a 6).
 *
 * Recorre el pipeline real SMILES -> Lexer -> Parser -> AST -> Grafo -> Semántico ->
 * Grupos -> Joback y valida:
 *
 * <ul>
 *   <li>Las seis moléculas de la Tabla 2 (metano, etano, propano, etanol, propanol,
 *       acetona): grupos funcionales y temperatura de ebullición estimada.</li>
 *   <li>Casos que deben fallar, clasificados por la fase que realmente los rechaza:
 *       errores léxicos (enlace triple '#', cloro 'Cl') y errores semánticos
 *       (exceso de valencia en O y en C).</li>
 * </ul>
 *
 * Es un {@code main} manual (sin dependencias de JUnit) que imprime PASS/FAIL.
 */
public final class MolecularTestMatrix {

    private static final double TB_TOLERANCE = 0.1; // K

    private static int totalTests = 0;
    private static int passedTests = 0;

    private MolecularTestMatrix() {
    }

    public static void main(String[] args) {
        System.out.println("======================================================================");
        System.out.println("     MATRIZ DE PRUEBAS DE ESTRUCTURAS MOLECULARES (Fases 1-6)");
        System.out.println("======================================================================\n");

        // 1. Moléculas válidas de la Tabla 2: grupos esperados y Tb esperada (K).
        testValid("Metano", "C", Map.of(JobackGroup.CH3, 1), 221.78);
        testValid("Etano", "CC", Map.of(JobackGroup.CH3, 2), 245.36);
        testValid("Propano", "CCC", Map.of(JobackGroup.CH3, 2, JobackGroup.CH2, 1), 268.24);
        testValid("Etanol", "CCO",
                Map.of(JobackGroup.CH3, 1, JobackGroup.CH2, 1, JobackGroup.OH, 1), 337.54);
        testValid("Propanol", "CCCO",
                Map.of(JobackGroup.CH3, 1, JobackGroup.CH2, 2, JobackGroup.OH, 1), 360.42);
        testValid("Acetona", "CC(=O)C",
                Map.of(JobackGroup.CH3, 2, JobackGroup.C_DOUBLE_O, 1), 322.11);

        System.out.println();

        // 2. Casos de error, cada uno etiquetado con la fase que lo detecta realmente.
        testError("Exceso de valencia en O", "C=O=C", Phase.SEMANTIC);
        testError("Exceso de valencia en C", "C(C)(C)(C)(C)C", Phase.SEMANTIC);
        testError("Enlace triple '#'", "C#C", Phase.LEXICAL);
        testError("Halógeno 'Cl'", "CCl", Phase.LEXICAL);

        System.out.println("\n======================================================================");
        System.out.printf(" RESUMEN FINAL: %d/%d pruebas exitosas (%.1f%%)%n",
                passedTests, totalTests, totalTests == 0 ? 0.0 : (passedTests * 100.0 / totalTests));
        System.out.println("======================================================================");

        if (passedTests != totalTests) {
            System.exit(1);
        }
    }

    private enum Phase {
        LEXICAL, SYNTACTIC, SEMANTIC
    }

    /**
     * Ejecuta el pipeline completo sobre una molécula válida y comprueba sus grupos y su Tb.
     */
    private static void testValid(String name, String smiles,
                                  Map<JobackGroup, Integer> expectedGroups, double expectedTb) {
        totalTests++;
        System.out.printf("[PRUEBA %d] %s (\"%s\") -> ", totalTests, name, smiles);
        try {
            Molecule ast = new Parser(new Lexer(smiles).tokenize()).parse();
            MolecularGraph graph = GraphBuilder.build(ast);
            AnalysisResult analysis = SemanticAnalyzer.validate(graph);
            GroupResult groups = GroupDetector.detect(graph, analysis);
            double tb = JobackEstimator.estimateTb(groups);

            boolean groupsOk = clean(groups.getGroupFrequencies()).equals(clean(expectedGroups));
            boolean tbOk = Math.abs(tb - expectedTb) <= TB_TOLERANCE;

            if (groupsOk && tbOk) {
                System.out.println("PASS");
                System.out.println("   Grupos: " + format(groups.getGroupFrequencies()));
                System.out.printf("   Tb estimada: %.2f K%n", tb);
                passedTests++;
            } else {
                System.out.println("FAIL");
                if (!groupsOk) {
                    System.out.println("   Grupos obtenidos: " + format(groups.getGroupFrequencies()));
                    System.out.println("   Grupos esperados: " + format(expectedGroups));
                }
                if (!tbOk) {
                    System.out.printf("   Tb obtenida: %.2f K, esperada: %.2f K%n", tb, expectedTb);
                }
            }
        } catch (Exception e) {
            System.out.println("FAIL - excepción inesperada");
            System.out.println("   " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /**
     * Comprueba que una molécula inválida falle en la fase esperada.
     */
    private static void testError(String name, String smiles, Phase expectedPhase) {
        totalTests++;
        System.out.printf("[PRUEBA %d - ERROR] %s (\"%s\") -> ", totalTests, name, smiles);
        try {
            Molecule ast = new Parser(new Lexer(smiles).tokenize()).parse();
            MolecularGraph graph = GraphBuilder.build(ast);
            AnalysisResult analysis = SemanticAnalyzer.validate(graph);
            GroupDetector.detect(graph, analysis);

            System.out.println("FAIL - no lanzó error y debía fallar en fase " + expectedPhase);
        } catch (LexicalException e) {
            report(Phase.LEXICAL, expectedPhase, e.getMessage());
        } catch (ParseException e) {
            report(Phase.SYNTACTIC, expectedPhase, e.getMessage());
        } catch (SemanticException e) {
            report(Phase.SEMANTIC, expectedPhase, e.getMessage());
        } catch (Exception e) {
            System.out.println("FAIL - excepción inesperada: " + e.getClass().getSimpleName());
        }
    }

    private static void report(Phase actual, Phase expected, String message) {
        if (actual == expected) {
            System.out.println("PASS - error en fase " + actual);
            System.out.println("   " + message);
            passedTests++;
        } else {
            System.out.println("FAIL - esperaba fase " + expected + " pero falló en " + actual);
            System.out.println("   " + message);
        }
    }

    private static Map<JobackGroup, Integer> clean(Map<JobackGroup, Integer> map) {
        Map<JobackGroup, Integer> result = new EnumMap<>(JobackGroup.class);
        map.forEach((k, v) -> {
            if (v != null && v > 0) {
                result.put(k, v);
            }
        });
        return result;
    }

    private static String format(Map<JobackGroup, Integer> map) {
        StringBuilder sb = new StringBuilder("{");
        clean(map).forEach((group, count) ->
                sb.append(group.getCode()).append(": ").append(count).append(", "));
        if (sb.length() > 1) {
            sb.setLength(sb.length() - 2);
        }
        return sb.append("}").toString();
    }
}
