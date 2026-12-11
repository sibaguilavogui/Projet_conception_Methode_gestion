package com.laginc.gestion.depot;

import com.laginc.gestion.modele.Role;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleDepot extends JpaRepository<Role, Long> {
}
