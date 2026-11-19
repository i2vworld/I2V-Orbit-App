package com.attendance.management.controller;

import com.attendance.management.dto.AdminUserInput;
import com.attendance.management.dto.BrandDto;
import com.attendance.management.dto.CatalogRowDto;
import com.attendance.management.dto.RoleDto;
import com.attendance.management.service.AdminWriteService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Write endpoints for the Admin workspace. Records can be created and edited
 * only — there is deliberately no DELETE. Every statement is parameterized.
 */
@RestController
@RequestMapping("/api/admin")
@Validated
public class AdminWriteController {

    private final AdminWriteService adminWriteService;

    public AdminWriteController(AdminWriteService adminWriteService) {
        this.adminWriteService = adminWriteService;
    }

    @PostMapping("/brands")
    public Map<String, Object> createBrand(@RequestBody BrandDto input) {
        adminWriteService.saveBrand(null, input);
        return Map.of("saved", true);
    }

    @PutMapping("/brands/{id}")
    public Map<String, Object> updateBrand(@PathVariable String id, @RequestBody BrandDto input) {
        adminWriteService.saveBrand(id, input);
        return Map.of("saved", true);
    }

    @PostMapping("/geo/{level}")
    public Map<String, Object> createGeo(@PathVariable String level,
                                         @RequestBody CatalogRowDto input) {
        adminWriteService.saveGeo(level, null, input);
        return Map.of("saved", true);
    }

    @PutMapping("/geo/{level}/{id}")
    public Map<String, Object> updateGeo(@PathVariable String level,
                                         @PathVariable String id,
                                         @RequestBody CatalogRowDto input) {
        adminWriteService.saveGeo(level, id, input);
        return Map.of("saved", true);
    }

    @PostMapping("/lookup-categories")
    public Map<String, Object> createLookupCategory(@RequestBody CatalogRowDto input) {
        adminWriteService.saveLookupCategory(null, input);
        return Map.of("saved", true);
    }

    @PutMapping("/lookup-categories/{id}")
    public Map<String, Object> updateLookupCategory(@PathVariable String id,
                                                    @RequestBody CatalogRowDto input) {
        adminWriteService.saveLookupCategory(id, input);
        return Map.of("saved", true);
    }

    @PostMapping("/lookup-items")
    public Map<String, Object> createLookupItem(@RequestBody CatalogRowDto input) {
        adminWriteService.saveLookupItem(null, input);
        return Map.of("saved", true);
    }

    @PutMapping("/lookup-items/{id}")
    public Map<String, Object> updateLookupItem(@PathVariable String id,
                                                @RequestBody CatalogRowDto input) {
        adminWriteService.saveLookupItem(id, input);
        return Map.of("saved", true);
    }

    @PostMapping("/modules")
    public Map<String, Object> createModule(@RequestBody CatalogRowDto input) {
        adminWriteService.saveModule(null, input);
        return Map.of("saved", true);
    }

    @PutMapping("/modules/{id}")
    public Map<String, Object> updateModule(@PathVariable String id,
                                            @RequestBody CatalogRowDto input) {
        adminWriteService.saveModule(id, input);
        return Map.of("saved", true);
    }

    @PostMapping("/features")
    public Map<String, Object> createFeature(@RequestBody CatalogRowDto input) {
        adminWriteService.saveFeature(null, input);
        return Map.of("saved", true);
    }

    @PutMapping("/features/{id}")
    public Map<String, Object> updateFeature(@PathVariable String id,
                                             @RequestBody CatalogRowDto input) {
        adminWriteService.saveFeature(id, input);
        return Map.of("saved", true);
    }

    @PostMapping("/roles")
    public Map<String, Object> createRole(@RequestBody RoleDto input) {
        adminWriteService.saveRole(null, input);
        return Map.of("saved", true);
    }

    @PutMapping("/roles/{id}")
    public Map<String, Object> updateRole(@PathVariable String id, @RequestBody RoleDto input) {
        adminWriteService.saveRole(id, input);
        return Map.of("saved", true);
    }

    @PostMapping("/users")
    public Map<String, Object> createUser(@RequestBody AdminUserInput input) {
        adminWriteService.saveUser(null, input);
        return Map.of("saved", true);
    }

    @PutMapping("/users/{id}")
    public Map<String, Object> updateUser(@PathVariable String id,
                                          @RequestBody AdminUserInput input) {
        adminWriteService.saveUser(id, input);
        return Map.of("saved", true);
    }

    @PutMapping("/users/{id}/password")
    public Map<String, Object> resetPassword(@PathVariable String id,
                                             @RequestBody com.attendance.management.dto.PasswordInput input) {
        adminWriteService.resetPassword(id, input.password());
        return Map.of("saved", true);
    }
}
