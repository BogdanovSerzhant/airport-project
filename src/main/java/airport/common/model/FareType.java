package airport.common.model;

public class FareType {

    private String code;
    private String name;
    private String cabinClass;
    private int checkedBags;
    private int bagMaxKg;
    private int carryOnKg;
    private boolean freeSeatChoice;
    private boolean refundable;

    public FareType() {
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

    public String getCabinClass() {
        return cabinClass;
    }

    public void setCabinClass(String cabinClass) {
        this.cabinClass = cabinClass;
    }

    public int getCheckedBags() {
        return checkedBags;
    }

    public void setCheckedBags(int checkedBags) {
        this.checkedBags = checkedBags;
    }

    public int getBagMaxKg() {
        return bagMaxKg;
    }

    public void setBagMaxKg(int bagMaxKg) {
        this.bagMaxKg = bagMaxKg;
    }

    public int getCarryOnKg() {
        return carryOnKg;
    }

    public void setCarryOnKg(int carryOnKg) {
        this.carryOnKg = carryOnKg;
    }

    public boolean isFreeSeatChoice() {
        return freeSeatChoice;
    }

    public void setFreeSeatChoice(boolean freeSeatChoice) {
        this.freeSeatChoice = freeSeatChoice;
    }

    public boolean isRefundable() {
        return refundable;
    }

    public void setRefundable(boolean refundable) {
        this.refundable = refundable;
    }
}
