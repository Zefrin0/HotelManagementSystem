public enum Role {
    CUSTOMER("Customer"), RECEPTIONIST("Receptionist"), ADMIN("Hotel Administrator"), EMPLOYEE("Staff"), MANAGER("Hotel Manager");
    public final String label;
    Role(String label) { this.label = label; }
}
