package smiles;

import java.util.List;

import smiles.ast.Ast.BondOrder;
import smiles.ast.Ast.Molecule;
import smiles.ast.AstPrinter;
import smiles.graph.GraphBuilder;
import smiles.graph.MolecularGraph;
import smiles.lexer.Lexer;
import smiles.lexer.Lexer.LexicalException;
import smiles.lexer.Lexer.Token;
import smiles.parser.Parser;
import smiles.parser.Parser.ParseException;

// Importaciones del Módulo Semántico e Identificación de Grupos
import smiles.semantic.GroupDetector;
import smiles.semantic.GroupResult;
import smiles.semantic.SemanticAnalyzer;
import smiles.semantic.SemanticAnalyzer.AnalysisResult;
import smiles.semantic.SemanticAnalyzer.SemanticException;

/**
 * Punto de entrada principal del compilador de SMILES.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Uso: java -jar target/smiles-compiler.jar \"<cadena SMILES>\"");
            System.exit(1);
        }

        String smiles = args;
        System.out.println("Entrada SMILES: " + smiles);

        try {
            // Fase 1: Análisis Léxico
            List<Token> tokens = new Lexer(smiles).tokenize();
            printTokens(tokens);

            // Fase 2: Análisis Sintáctico (AST)
            Molecule ast = new Parser(tokens).parse();
            printSyntaxOk(ast);

            // Fase 3: Grafo Molecular
            MolecularGraph graph = GraphBuilder.build(ast);
            printGraph(graph);

            // Fase 4: Análisis Semántico Molecular (Integrante 2)
            AnalysisResult analysisResult = SemanticAnalyzer.validate(graph);
            printSemanticOk(analysisResult);

            // Fase 5: Identificación de Grupos Funcionales Joback (Integrante 2)
            GroupResult groupResult = GroupDetector.detect(graph, analysisResult);
            printGroups(groupResult);

        } catch (LexicalException e) {
            printError(smiles, e.getMessage(), e.getPosition());
            System.exit(1);
        } catch (ParseException e) {
            printError(smiles, e.getMessage(), e.getPosition());
            System.exit(1);
        } catch (SemanticException e) {
            System.err.println("\n[ERROR SEMÁNTICO] " + e.getMessage());
            System.exit(1);
        }
    }

    private static void printTokens(List<Token> tokens) {
        System.out.println();
        System.out.println("== Fase 1: análisis léxico ==");
        System.out.printf("%-4s %-8s %-7s %s%n", "#", "Tipo", "Lexema", "Columna");
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            System.out.printf("%-4d %-8s %-7s %d%n", i + 1, t.type(), t.lexeme(), t.position() + 1);
        }
        System.out.println();
        StringBuilder sequence = new StringBuilder("Secuencia:");
        for (Token t : tokens) {
            sequence.append(' ').append(t);
        }
        System.out.println(sequence);
    }

    private static void printSyntaxOk(Molecule ast) {
        System.out.println();
        System.out.println("== Fase 2: análisis sintáctico ==");
        System.out.println("Sintaxis correcta. AST construido:");
        System.out.println();
        System.out.println(AstPrinter.print(ast));
    }

    private static void printGraph(MolecularGraph graph) {
        System.out.println();
        System.out.println("== Fase 3: grafo molecular ==");
        System.out.println(graph.atoms().size() + " átomos, " + graph.bonds().size() + " enlaces");
        System.out.println();
        System.out.println("Átomos (nodos):");
        System.out.printf("%-6s %-9s %-8s %-6s %-11s %s%n",
                "Átomo", "Elemento", "Columna", "Grado", "Σ órdenes", "Vecinos");
        for (MolecularGraph.Atom a : graph.atoms()) {
            StringBuilder neighbors = new StringBuilder();
            for (int n : graph.neighbors(a.index())) {
                if (neighbors.length() > 0) {
                    neighbors.append(", ");
                }
                neighbors.append(label(graph.atom(n)));
            }
            System.out.printf("%-6s %-9s %-8d %-6d %-11d %s%n",
                    label(a), a.element(), a.position() + 1,
                    graph.degree(a.index()), graph.bondOrderSum(a.index()),
                    neighbors.length() == 0 ? "-" : neighbors);
        }

        if (!graph.bonds().isEmpty()) {
            System.out.println();
            System.out.println("Enlaces (aristas):");
            System.out.printf("%-4s %-8s %s%n", "#", "Orden", "Átomos");
            int i = 1;
            for (MolecularGraph.Bond b : graph.bonds()) {
                String symbol = b.order() == BondOrder.DOUBLE ? "=" : "-";
                System.out.printf("%-4d %-8s %s %s %s%n", i++, b.order(),
                        label(graph.atom(b.from())), symbol, label(graph.atom(b.to())));
            }
        }
    }

    private static void printSemanticOk(AnalysisResult analysisResult) {
        System.out.println();
        System.out.println("== Fase 4: análisis semántico molecular ==");
        System.out.println("Estructura semánticamente válida.");
        System.out.println("Cálculo de Hidrógenos Implícitos (H_implícitos = Valencia_Máx - Σ_órdenes):");
        analysisResult.getImplicitHydrogens().forEach((atomIdx, hCount) -> 
            System.out.printf("  - Átomo %d: %d H implícito(s)%n", atomIdx + 1, hCount)
        );
    }

    private static void printGroups(GroupResult groupResult) {
        System.out.println();
        System.out.println("== Fase 5: identificación de grupos funcionales (Joback) ==");
        System.out.println(groupResult.toString());
    }

    private static String label(MolecularGraph.Atom a) {
        return a.element() + (a.index() + 1);
    }

    private static void printError(String input, String message, int position) {
        System.err.println();
        System.err.println(message);
        System.err.println("  " + input);
        System.err.println("  " + " ".repeat(position) + "^");
    }
}
}
