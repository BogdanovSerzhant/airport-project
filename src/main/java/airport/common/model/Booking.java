package airport.common.model;

public class Booking {

    private int id;
    private String pnr;
    private int passengerId;
    private int flightId;
    private String fareCode;
    private String seatNumber;
    private double farePrice;
    private double seatFee;
    private Double refund;
    private boolean cancelledByFlight;
    private String status;
    private String createdAt;
    private Integer createdBy;

    public Booking() {
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getPnr() {
        return pnr;
    }

    public void setPnr(String pnr) {
        this.pnr = pnr;
    }

    public int getPassengerId() {
        return passengerId;
    }

    public void setPassengerId(int passengerId) {
        this.passengerId = passengerId;
    }

    public int getFlightId() {
        return flightId;
    }

    public void setFlightId(int flightId) {
        this.flightId = flightId;
    }

    public String getFareCode() {
        return fareCode;
    }

    public void setFareCode(String fareCode) {
        this.fareCode = fareCode;
    }

    public String getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(String seatNumber) {
        this.seatNumber = seatNumber;
    }

    public double getFarePrice() {
        return farePrice;
    }

    public void setFarePrice(double farePrice) {
        this.farePrice = farePrice;
    }

    public double getSeatFee() {
        return seatFee;
    }

    public void setSeatFee(double seatFee) {
        this.seatFee = seatFee;
    }

    public Double getRefund() {
        return refund;
    }

    public void setRefund(Double refund) {
        this.refund = refund;
    }

    public boolean isCancelledByFlight() {
        return cancelledByFlight;
    }

    public void setCancelledByFlight(boolean cancelledByFlight) {
        this.cancelledByFlight = cancelledByFlight;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public Integer getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Integer createdBy) {
        this.createdBy = createdBy;
    }
}
