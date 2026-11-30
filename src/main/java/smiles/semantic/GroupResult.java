package smiles.semantic;

import java.util.Collections;
import java.util.Map;

/**
 * Contiene el recuento consolidado de grupos funcionales identificados en la molécula.
 */
public final class GroupResult {

    private final Map<JobackGroup, Integer> groupFrequencies;
    private final int totalGroupsCount;

    public GroupResult(Map<JobackGroup, Integer> groupFrequencies) {
        if (groupFrequencies == null) {
            this.groupFrequencies = Collections.emptyMap();
            this.totalGroupsCount = 0;
        } else {
            this.groupFrequencies = Collections.unmodifiableMap(groupFrequencies);
            this.totalGroupsCount = groupFrequencies.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    /**
     * Retorna el mapa inmutable con la frecuencia de cada grupo de Joback.
     */
    public Map<JobackGroup, Integer> getGroupFrequencies() {
        return groupFrequencies;
    }

    /**
     * Retorna la frecuencia de un grupo específico (0 si no está presente).
     */
    public int getFrequency(JobackGroup group) {
        return groupFrequencies.getOrDefault(group, 0);
    }

    /**
     * Retorna el número total de grupos funcionales identificados en la molécula.
     */
    public int getTotalGroupsCount() {
        return totalGroupsCount;
    }

    /**
     * Indica si la molécula contiene al menos un grupo detectado.
     */
    public boolean hasGroups() {
        return !groupFrequencies.isEmpty();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("--- Resumen de Grupos Funcionales (Joback) ---\n");
        if (groupFrequencies.isEmpty()) {
            sb.append(" No se detectaron grupos funcionales.\n");
        } else {
            groupFrequencies.forEach((group, count) -> 
                sb.append(String.format("  - %-25s : %d\n", group.toString(), count))
            );
            sb.append(String.format(" Total de grupos identificados: %d\n", totalGroupsCount));
        }
        return sb.toString();
    }
}
