package uz.shop.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Telegram'ni akkauntga bog'lash kodi: bir martalik, 10 daqiqa amal qiladi, ishlatilgach o'chiriladi. */
@Entity
@Table(name = "telegram_link_codes")
public class TelegramLinkCode {

    @Id
    @Column(length = 16)
    private String code;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected TelegramLinkCode() {
    }

    public TelegramLinkCode(String code, Long userId, Instant expiresAt) {
        this.code = code;
        this.userId = userId;
        this.expiresAt = expiresAt;
    }

    public boolean isExpiredAt(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public String getCode() {
        return code;
    }

    public Long getUserId() {
        return userId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
