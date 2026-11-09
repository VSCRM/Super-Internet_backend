package net.superinternet.backend.repository;

import jakarta.transaction.Transactional;
import net.superinternet.backend.TestcontainersConfiguration;
import net.superinternet.backend.entity.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
public class ContractRepositoryTest {
    @Autowired
    private UserRepository users;
    @Autowired
    private ContractRepository contracts;

    private User savedClient(String email) {
        User user = new User();
        user.setEmail(email);
        user.setRole(Role.CLIENT);
        return users.saveAndFlush(user);
    }

    private Contract newContract(User owner, String equipmentId) {
        Contract contract = new Contract();
        contract.setUser(owner);
        contract.setFio("Іваненко Іван Іванович");
        contract.setPhone("+380501234567");
        contract.setEmail(owner.getEmail());
        contract.setAddress("Калуш, вул. Тестова 1");
        contract.setServiceType(ServiceType.INTERNET);
        contract.setEquipmentId(equipmentId);
        return contract;
    }

    @Test
    void savesContractWithPendingStatusAndFindsByUser() {
        User client = savedClient("c1@gmail.com");

        Contract saved = contracts.saveAndFlush(newContract(client, "EQ1001"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getStatus()).isEqualTo(ContractStatus.PENDING);
        assertThat(contracts.findByUserId(client.getId())).isPresent();
        assertThat(contracts.existsByEquipmentId("EQ1001")).isTrue();
    }

    @Test
    void allowsOnlyOneContractPerClient() {
        User client = savedClient("c2@gmail.com");
        contracts.saveAndFlush(newContract(client, "EQ2001"));

        assertThatThrownBy(() -> contracts.saveAndFlush(newContract(client, "EQ2002"))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void equipmentIdIsUnique() {
        contracts.saveAndFlush(newContract(savedClient("c3@gmail.com"), "EQ3001"));

        assertThatThrownBy(() -> contracts.saveAndFlush(newContract(savedClient("c4@gmail.com"), "EQ3001"))).isInstanceOf(DataIntegrityViolationException.class);
    }
}
