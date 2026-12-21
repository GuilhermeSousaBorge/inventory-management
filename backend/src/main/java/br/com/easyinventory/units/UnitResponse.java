package br.com.easyinventory.units;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Como uma unidade sai na API. */
public record UnitResponse(UUID id, String name, @Schema(nullable = true) String address, boolean active) {

    static UnitResponse from(Unit unit) {
        return new UnitResponse(unit.getId(), unit.getName(), unit.getAddress(), unit.isActive());
    }
}
