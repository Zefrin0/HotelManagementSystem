public enum Role {
    CUSTOMER("Customer"), RECEPTIONIST("Receptionist"), MANAGER("Manager"), ADMIN("Hotel Administrator");
    public final String label;
    Role(String label) { this.label = label; }
}
