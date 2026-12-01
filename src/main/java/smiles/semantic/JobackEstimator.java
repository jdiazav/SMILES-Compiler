package smiles.semantic;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Motor termodinámico de Joback (Fase 6).
 *
 * Estima la temperatura de ebullición normal a partir de los grupos funcionales
 * detectados, usando la contribución de grupos del método de Joback (1987):
 *
 * <pre>
 *   Tb = 198.2 + Σ ( N_i · Cb,i )   [K]
 * </pre>
 *
 * donde {@code N_i} es la cantidad de veces que aparece el grupo {@code i} y
 * {@code Cb,i} su contribución a la temperatura de ebullición (en K).
 *
 * Las contribuciones provienen de la tabla original de Joback (K. G. Joback &amp;
 * R. C. Reid, 1987) y están centralizadas en {@link #CONTRIBUTIONS} para poder
 * ajustarlas en un único lugar.
 */
public final class JobackEstimator {

    /** Término constante de la ecuación de Joback para la temperatura de ebullición (K). */
    public static final double BASE_TB = 198.2;

    /** Contribución Cb,i (K) de cada grupo funcional soportado. */
    private static final Map<JobackGroup, Double> CONTRIBUTIONS = new EnumMap<>(JobackGroup.class);

    static {
        CONTRIBUTIONS.put(JobackGroup.CH3, 23.58);
        CONTRIBUTIONS.put(JobackGroup.CH2, 22.88);
        CONTRIBUTIONS.put(JobackGroup.CH, 21.74);
        CONTRIBUTIONS.put(JobackGroup.C_QUAT, 18.25);
        CONTRIBUTIONS.put(JobackGroup.OH, 92.88);
        CONTRIBUTIONS.put(JobackGroup.C_DOUBLE_O, 76.75);
        CONTRIBUTIONS.put(JobackGroup.NH2, 73.23);
        CONTRIBUTIONS.put(JobackGroup.NH, 50.17);
        CONTRIBUTIONS.put(JobackGroup.N_TERT, 11.74);
    }

    /** Aporte de un grupo concreto al sumatorio: (grupo, Ni, Cb,i, Ni·Cb,i). */
    public record Contribution(JobackGroup group, int count, double perGroup, double total) {
    }

    private JobackEstimator() {
        // Clase de utilidad no instanciable
    }

    /**
     * Contribución Cb,i (K) de un grupo de Joback.
     *
     * @throws SemanticAnalyzer.SemanticException si el grupo no tiene contribución tabulada
     */
    public static double contributionOf(JobackGroup group) {
        Double value = CONTRIBUTIONS.get(group);
        if (value == null) {
            throw new SemanticAnalyzer.SemanticException(
                    "No hay contribución de Joback tabulada para el grupo " + group + ".");
        }
        return value;
    }

    /**
     * Calcula la temperatura de ebullición estimada (K) a partir de los grupos detectados.
     */
    public static double estimateTb(GroupResult groupResult) {
        if (groupResult == null) {
            throw new SemanticAnalyzer.SemanticException(
                    "Error: el resultado de grupos funcionales es nulo.");
        }
        double sum = BASE_TB;
        for (Map.Entry<JobackGroup, Integer> entry : groupResult.getGroupFrequencies().entrySet()) {
            sum += entry.getValue() * contributionOf(entry.getKey());
        }
        return sum;
    }

    /**
     * Desglose por grupo del sumatorio de Joback, útil para mostrar el cálculo paso a paso.
     */
    public static List<Contribution> breakdown(GroupResult groupResult) {
        List<Contribution> result = new ArrayList<>();
        if (groupResult == null) {
            return result;
        }
        for (Map.Entry<JobackGroup, Integer> entry : groupResult.getGroupFrequencies().entrySet()) {
            JobackGroup group = entry.getKey();
            int count = entry.getValue();
            double perGroup = contributionOf(group);
            result.add(new Contribution(group, count, perGroup, count * perGroup));
        }
        return result;
    }
}
