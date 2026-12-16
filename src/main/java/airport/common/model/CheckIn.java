package airport.common.model;

public class CheckIn {

    private int bookingId;
    private String channel;
    private String checkedInAt;
    private Integer agentId;
    private boolean documentChecked;
    private String boardingPassCode;
    private String boardedAt;

    public CheckIn() {
    }

    public int getBookingId() {
        return bookingId;
    }

    public void setBookingId(int bookingId) {
        this.bookingId = bookingId;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(String checkedInAt) {
        this.checkedInAt = checkedInAt;
    }

    public Integer getAgentId() {
        return agentId;
    }

    public void setAgentId(Integer agentId) {
        this.agentId = agentId;
    }

    public boolean isDocumentChecked() {
        return documentChecked;
    }

    public void setDocumentChecked(boolean documentChecked) {
        this.documentChecked = documentChecked;
    }

    public String getBoardingPassCode() {
        return boardingPassCode;
    }

    public void setBoardingPassCode(String boardingPassCode) {
        this.boardingPassCode = boardingPassCode;
    }

    public String getBoardedAt() {
        return boardedAt;
    }

    public void setBoardedAt(String boardedAt) {
        this.boardedAt = boardedAt;
    }
}
