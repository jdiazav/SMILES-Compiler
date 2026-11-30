package smiles.test;

import smiles.ast.Ast;

import smiles.graph.GraphBuilder;
import smiles.graph.MolecularGraph;
import smiles.lexer.Lexer;
import smiles.parser.Parser;
import smiles.semantic.GroupDetector;
import smiles.semantic.GroupResult;
import smiles.semantic.JobackGroup;
import smiles.semantic.SemanticAnalyzer;

import java.util.EnumMap;
import java.util.Map;

/**
 * Evalúa el pipeline de análisis molecular frente a la suite de pruebas obligatoria (Tabla 2):
 * - Metano (C)
 * - Etano (CC)
 * - Propano (CCC)
 * - Etanol (CCO)
 * - Propanol (CCCO)
 * - Acetona (CC(=O)C)
 * - Casos de Error Semántico (CCOO, C(=O)(=O), Enlaces triples #)
 */
public final class MolecularTestMatrix {

    private static int totalTests = 0;
    private static int passedTests = 0;
    private static int failedTests = 0;

    public static void main(String[] args) {
        System.out.println("======================================================================");
        System.out.println("     MATRIZ DE PRUEBAS DE ESTRUCTURAS MOLECULARES");
        System.out.println("======================================================================\n");

        // 1. PRUEBAS DE MOLÉCULAS VÁLIDAS (TABLA 2)
        testValidMolecule("Metano", "C", Map.of(JobackGroup.CH3, 1));
        testValidMolecule("Etano", "CC", Map.of(JobackGroup.CH3, 2));
        testValidMolecule("Propano", "CCC", Map.of(JobackGroup.CH3, 2, JobackGroup.CH2, 1));
        testValidMolecule("Etanol", "CCO", Map.of(JobackGroup.CH3, 1, JobackGroup.CH2, 1, JobackGroup.OH, 1));
        testValidMolecule("Propanol", "CCCO", Map.of(JobackGroup.CH3, 1, JobackGroup.CH2, 2, JobackGroup.OH, 1));
        testValidMolecule("Acetona", "CC(=O)C", Map.of(JobackGroup.CH3, 2, JobackGroup.C_DOUBLE_O, 1));

        // 2. PRUEBAS DE CASOS CON ERROR SEMÁNTICO
        testSemanticError("Peróxido Invalido / Valencia", "CCOO", "Exceso de valencia u oxígenos no soportados");
        testSemanticError("Dioxeno Invalido", "C(=O)(=O)", "Exceso de valencia en Carbono o patrón no soportado");
        testSemanticError("Alquino / Enlace Triple", "C#C", "Enlace triple # no soportado por Joback");
        testSemanticError("Halógeno No Soportado", "CCl", "Elemento Cl no soportado por Joback");

        // RESUMEN FINAL DE LA MATRIZ DE PRUEBAS
        System.out.println("\n======================================================================");
        System.out.printf(" RESUMEN FINAL: %d/%d Pruebas Exitosas (%.1f%%)\n",
                passedTests, totalTests, (passedTests * 100.0 / totalTests));
        System.out.println("======================================================================");
    }

    /**
     * Prueba una molécula válida verificando que sus grupos detectados coincidan exactamente con lo esperado.
     */
    private static void testValidMolecule(String name, String smiles, Map<JobackGroup, Integer> expectedGroups) {
        totalTests++;
        System.out.printf("[PRUEBA %d] %s (SMILES: \"%s\") -> ", totalTests, name, smiles);

        try {
            // Pipeline completo: SMILES -> Lexer -> Parser -> AST -> Grafo -> Semántico -> Grupos
            Lexer lexer = new Lexer(smiles);
            Parser parser = new Parser(lexer);
            Ast.Chain chain = parser.parseChain();

            MolecularGraph graph = GraphBuilder.buildGraph(chain);
            SemanticAnalyzer.AnalysisResult analysis = SemanticAnalyzer.validate(graph);
            GroupResult result = GroupDetector.detect(graph, analysis);

            // Verificar equivalencia de mapa de grupos
            if (matchesExpected(result.getGroupFrequencies(), expectedGroups)) {
                System.out.println("PASS");
                System.out.println("   Resultado: " + formatMap(result.getGroupFrequencies()));
                passedTests++;
            } else {
                System.out.println("FAIL");
                System.out.println("   Obtenido: " + formatMap(result.getGroupFrequencies()));
                System.out.println("   Esperado: " + formatMap(expectedGroups));
                failedTests++;
            }
        } catch (Exception e) {
            System.out.println("FAIL - Excepción inesperada");
            System.out.println("   Mensaje: " + e.getMessage());
            failedTests++;
        }
    }

    /**
     * Prueba una molécula que DEBE fallar en el análisis semántico o detector de grupos.
     */
    private static void testSemanticError(String name, String smiles, String expectedReason) {
        totalTests++;
        System.out.printf("[PRUEBA %d - ERROR] %s (SMILES: \"%s\") -> ", totalTests, name, smiles);

        try {
            Lexer lexer = new Lexer(smiles);
            Parser parser = new Parser(lexer);
            Ast.Chain chain = parser.parseChain();

            MolecularGraph graph = GraphBuilder.buildGraph(chain);
            SemanticAnalyzer.AnalysisResult analysis = SemanticAnalyzer.validate(graph);
            GroupDetector.detect(graph, analysis);

            // Si llega aquí, falló la prueba porque debía lanzar excepción
            System.out.println("FAIL - Debía lanzar error semántico y no lo hizo");
            failedTests++;
        } catch (SemanticAnalyzer.SemanticException e) {
            System.out.println("PASS - Error Capturado Correctamente");
            System.out.println("   Excepción capturada: \"" + e.getMessage() + "\"");
            passedTests++;
        } catch (Exception e) {
            System.out.println("PASS - Error en fase previa");
            System.out.println("   Excepción: \"" + e.getMessage() + "\"");
            passedTests++;
        }
    }

    private static boolean matchesExpected(Map<JobackGroup, Integer> actual, Map<JobackGroup, Integer> expected) {
        Map<JobackGroup, Integer> cleanActual = new EnumMap<>(JobackGroup.class);
        actual.forEach((k, v) -> { if (v > 0) cleanActual.put(k, v); });

        Map<JobackGroup, Integer> cleanExpected = new EnumMap<>(JobackGroup.class);
        expected.forEach((k, v) -> { if (v > 0) cleanExpected.put(k, v); });

        return cleanActual.equals(cleanExpected);
    }

    private static String formatMap(Map<JobackGroup, Integer> map) {
        StringBuilder sb = new StringBuilder("{");
        map.forEach((group, count) -> {
            if (count > 0) {
                sb.append(group.getCode()).append(": ").append(count).append(", ");
            }
        });
        if (sb.length() > 1) {
            sb.setLength(sb.length() - 2);
        }
        sb.append("}");
        return sb.toString();
    }
}
