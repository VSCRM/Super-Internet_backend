package net.superinternet.backend.web;

import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.EquipmentStatus;
import net.superinternet.backend.entity.Role;
import net.superinternet.backend.entity.User;
import net.superinternet.backend.repository.UserRepository;
import net.superinternet.backend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class EquipmentFlowTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private JwtService jwtService;

    private User save(Role role, String email) {
        User user = new User();
        user.setEmail(email);
        user.setRole(role);
        user.setPasswordHash("$2a$10$unused");
        return users.saveAndFlush(user);
    }

    // A client whose contract was already approved: equipment is assigned and waiting for connection
    private User approvedClient(String email) {
        User user = save(Role.CLIENT, email);
        user.setConnectionApproved(true);
        user.setEquipmentStatus(EquipmentStatus.PENDING);
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    private ResultActions patchStatus(User actor, Long targetId, String json) throws Exception {
        return mockMvc.perform(patch("/api/users/" + targetId + "/equipment-status").header("Authorization",
                bearer(actor)).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void supportMovesEquipmentThroughStatusesAndClientSeesIt() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = approvedClient("c1@gmail.com");

        patchStatus(support, client.getId(), "{\"equipmentStatus\":\"ONLINE\"}").andExpect(status().isOk()).andExpect(jsonPath("$.equipmentStatus").value("ONLINE")).andExpect(jsonPath("$.connectionApproved").value(true));
        patchStatus(support, client.getId(), "{\"equipmentStatus\":\"OFFLINE\"}").andExpect(jsonPath("$.equipmentStatus").value("OFFLINE"));
        patchStatus(support, client.getId(), "{\"equipmentStatus\":\"ONLINE\"}").andExpect(jsonPath("$.equipmentStatus").value("ONLINE"));

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(client))).andExpect(status().isOk()).andExpect(jsonPath("$.equipmentStatus").value("ONLINE")).andExpect(jsonPath("$.connectionApproved").value(true));
    }

    @Test
    void adminMayChangeStatusToo() throws Exception {
        User admin = save(Role.ADMIN, "a1@gmail.com");
        User client = approvedClient("c1@gmail.com");

        patchStatus(admin, client.getId(), "{\"equipmentStatus\":\"OFFLINE\"}").andExpect(status().isOk()).andExpect(jsonPath("$.equipmentStatus").value("OFFLINE"));
    }

    @Test
    void clientWithoutApprovedContractHasNoEquipmentYet() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = save(Role.CLIENT, "c1@gmail.com");

        patchStatus(support, client.getId(), "{\"equipmentStatus\":\"ONLINE\"}").andExpect(status().isConflict());

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(client))).andExpect(jsonPath("$.connectionApproved").value(false));
    }

    @Test
    void clientCannotChangeEvenOwnStatus() throws Exception {
        User client = approvedClient("c1@gmail.com");

        patchStatus(client, client.getId(), "{\"equipmentStatus\":\"ONLINE\"}").andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/users/" + client.getId() + "/equipment-status").contentType(MediaType.APPLICATION_JSON).content("{\"equipmentStatus\":\"ONLINE\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownUserAndStaffTargetAreNotFound() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User otherStaff = save(Role.SUPPORT, "s2@gmail.com");

        patchStatus(support, 999999L, "{\"equipmentStatus\":\"ONLINE\"}").andExpect(status().isNotFound());
        patchStatus(support, otherStaff.getId(), "{\"equipmentStatus\":\"ONLINE\"}").andExpect(status().isNotFound());
    }

    @Test
    void invalidBodiesAreRejectedAndStatusStaysUnchanged() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = approvedClient("c1@gmail.com");

        patchStatus(support, client.getId(), "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.equipmentStatus").exists());
        patchStatus(support, client.getId(), "{\"equipmentStatus\":\"BROKEN\"}").andExpect(status().isBadRequest());
        patchStatus(support, client.getId(), "{\"equipmentStatus\":null}").andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/users/" + client.getId()).header("Authorization", bearer(support))).andExpect(jsonPath("$.equipmentStatus").value("PENDING"));
    }

    @Test
    void connectionApprovedCannotBeSetThroughTheBody() throws Exception {
        User support = save(Role.SUPPORT, "s1@gmail.com");
        User client = save(Role.CLIENT, "c1@gmail.com");

        // The extra field is ignored, so an unapproved client still has no equipment
        patchStatus(support, client.getId(), "{\"equipmentStatus\":\"ONLINE\",\"connectionApproved\":true}").andExpect(status().isConflict());
    }
}
