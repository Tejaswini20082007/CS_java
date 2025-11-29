public class Buyer {
    private int id;
    private String name;
    private String phone;
    private String email;

    public Buyer(int id, String name, String phone, String email) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.email = email;
    }

    public Buyer(String name, String phone, String email) {
        this(-1, name, phone, email);
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
}
