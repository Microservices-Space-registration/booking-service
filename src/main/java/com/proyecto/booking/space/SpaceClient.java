package com.proyecto.booking.space;

import com.proyecto.booking.identity.CallerIdentity;

/** Puerto hacia el catálogo de espacios (resource-service). */
public interface SpaceClient {

    /**
     * @throws SpaceNotFoundException si el espacio no existe o no está ACTIVE
     * @throws SpaceUnavailableException si no se pudo consultar (RN-BKG-07: no se asume nada)
     */
    SpaceInfo getActiveSpace(String spaceId, CallerIdentity caller);
}
