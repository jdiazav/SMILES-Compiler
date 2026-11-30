package smiles.semantic;

/**
 * Grupos funcionales reconocidos para la estimación de propiedades mediante el Método de Joback.
 */
public enum JobackGroup {
    // Grupos Alifáticos de Carbono (sp3)
    CH3("-CH3", "Metilo"),
    CH2("-CH2-", "Metileno"),
    CH(">CH-", "Metino"),
    C_QUAT(">C<", "Carbono cuaternario"),

    // Grupos Oxigenados
    OH("-OH", "Hidroxilo (Alcohol)"),
    C_DOUBLE_O(">C=O", "Carbonilo / Cetona"),

    // Grupos Nitrogenados (Aminas)
    NH2("-NH2", "Amina primaria"),
    NH(">NH", "Amina secundaria"),
    N_TERT(">N-", "Amina terciaria");

    private final String code;
    private final String description;

    JobackGroup(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return String.format("%s (%s)", code, description);
    }
}
