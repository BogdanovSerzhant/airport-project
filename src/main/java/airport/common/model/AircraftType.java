package airport.common.model;

public class AircraftType {

    private int id;
    private String code;
    private String name;
    private int businessRows;
    private String businessLayout;
    private int economyRows;
    private String economyLayout;
    private String exitRows;
    private int checkinDesks;

    public AircraftType() {
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getBusinessRows() {
        return businessRows;
    }

    public void setBusinessRows(int businessRows) {
        this.businessRows = businessRows;
    }

    public String getBusinessLayout() {
        return businessLayout;
    }

    public void setBusinessLayout(String businessLayout) {
        this.businessLayout = businessLayout;
    }

    public int getEconomyRows() {
        return economyRows;
    }

    public void setEconomyRows(int economyRows) {
        this.economyRows = economyRows;
    }

    public String getEconomyLayout() {
        return economyLayout;
    }

    public void setEconomyLayout(String economyLayout) {
        this.economyLayout = economyLayout;
    }

    public String getExitRows() {
        return exitRows;
    }

    public void setExitRows(String exitRows) {
        this.exitRows = exitRows;
    }

    public int getCheckinDesks() {
        return checkinDesks;
    }

    public void setCheckinDesks(int checkinDesks) {
        this.checkinDesks = checkinDesks;
    }
}
