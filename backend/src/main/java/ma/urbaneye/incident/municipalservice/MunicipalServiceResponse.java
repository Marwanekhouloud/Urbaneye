package ma.urbaneye.incident.municipalservice;

public record MunicipalServiceResponse(Long id, String name) {
    public static MunicipalServiceResponse from (MunicipalService s){
        return new MunicipalServiceResponse(s.getId(), s.getName());

    }
}
