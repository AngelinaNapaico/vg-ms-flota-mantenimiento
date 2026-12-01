package pe.edu.vallegrande.vgmsfleetmaintenance.domain.port.out;

import reactor.core.publisher.Mono;

public interface MaintenanceOrderSchemaRepositoryPort {
    Mono<Void> initializeDatabase();
}
