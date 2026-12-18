package ma.urbaneye.incident.event;



public class IncidentEvent {
    private long incidentId;
    private String description;
    private String category;
    public IncidentEvent(){}
    public IncidentEvent(long incidentId, String description, String category){
        this.incidentId = incidentId;
        this.description = description;
        this.category = category;
    }
    public Long getIncidentId(){
        return incidentId;
    }
    public String getDescription() {
        return description;
    }
    public String getCategory() {
        return category;
    }
}
