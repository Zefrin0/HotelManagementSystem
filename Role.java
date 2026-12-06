public enum Role {
    CUSTOMER("Customer"), RECEPTIONIST("Receptionist"), ADMIN("Hotel Administrator"), EMPLOYEE("Staff");
    public final String label;
    Role(String label) { this.label = label; }
}
