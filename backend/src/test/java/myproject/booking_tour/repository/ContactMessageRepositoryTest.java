package myproject.booking_tour.repository;

import myproject.booking_tour.entity.ContactMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ContactMessageRepositoryTest {

    @Autowired
    private ContactMessageRepository contactMessageRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    /**
     * createdAt mang @CreationTimestamp nen Hibernate ghi de gia tri dat bang
     * setter: hai dong luu cach nhau vai micro giay, va test nay truoc day dat
     * hay truot tuy vao dong ho. Ghi thang xuong bang moi co dinh duoc no.
     */
    private void setCreatedAt(ContactMessage message, LocalDateTime createdAt) {
        entityManager.flush();
        jdbcTemplate.update("UPDATE contact_messages SET created_at = ? WHERE id = ?", createdAt, message.getId());
        entityManager.clear();
    }

    @Test
    void findAllByOrderByCreatedAtDesc_ShouldReturnMessagesInDescendingOrder() {
        // Arrange
        ContactMessage msg1 = new ContactMessage();
        msg1.setFullName("User One");
        msg1.setEmail("test1@test.com");
        msg1.setSubject("Subject 1");
        msg1.setMessage("Message 1");
        contactMessageRepository.save(msg1);
        setCreatedAt(msg1, LocalDateTime.now().minusDays(2));

        ContactMessage msg2 = new ContactMessage();
        msg2.setFullName("User Two");
        msg2.setEmail("test2@test.com");
        msg2.setSubject("Subject 2");
        msg2.setMessage("Message 2");
        contactMessageRepository.save(msg2);
        setCreatedAt(msg2, LocalDateTime.now().minusDays(1));

        // Act
        List<ContactMessage> result = contactMessageRepository.findAllByOrderByCreatedAtDesc();

        // Assert
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getEmail()).isEqualTo("test2@test.com"); // Newer message first
        assertThat(result.get(1).getEmail()).isEqualTo("test1@test.com"); // Older message second
    }
}
