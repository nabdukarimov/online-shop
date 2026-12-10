package uz.shop.auth;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import uz.shop.auth.entity.Role;
import uz.shop.auth.service.AdminInitializer;
import uz.shop.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminInitializerTest extends IntegrationTest {

    @Test
    void createsAdminOnceFromEnv() throws Exception {
        AdminInitializer init = new AdminInitializer(userRepository, passwordEncoder, ADMIN_PHONE, ADMIN_PASS);
        init.run(new DefaultApplicationArguments());
        init.run(new DefaultApplicationArguments());

        assertThat(userRepository.findAll()).hasSize(1);
        assertThat(userRepository.findByPhone(ADMIN_PHONE).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
        login(ADMIN_PHONE, ADMIN_PASS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    @Test
    void skipsWhenEnvNotSet() throws Exception {
        new AdminInitializer(userRepository, passwordEncoder, "", "").run(new DefaultApplicationArguments());
        assertThat(userRepository.count()).isZero();
    }
}
