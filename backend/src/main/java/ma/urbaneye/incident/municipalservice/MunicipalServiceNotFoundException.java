package ma.urbaneye.incident.municipalservice;

public class MunicipalServiceNotFoundException extends RuntimeException {
    public MunicipalServiceNotFoundException(Long id) {
        super("service municipale introuvable" + id);
    }
}
