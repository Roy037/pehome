package vn.hoidanit.jobhunter.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.hoidanit.jobhunter.domain.User;
import vn.hoidanit.jobhunter.service.TelegramService;
import vn.hoidanit.jobhunter.service.UserService;
import vn.hoidanit.jobhunter.util.annotation.ApiMessage;
import vn.hoidanit.jobhunter.util.error.IdInvalidException;
import vn.hoidanit.jobhunter.util.error.PermissionException;

@RestController
@RequestMapping("/api/v1/me/telegram")
public class TelegramController {

    private final TelegramService telegramService;
    private final UserService userService;

    public TelegramController(TelegramService telegramService, UserService userService) {
        this.telegramService = telegramService;
        this.userService = userService;
    }

    @GetMapping
    @ApiMessage("Telegram alert status")
    public ResponseEntity<Map<String, Boolean>> status() throws IdInvalidException {
        User user = this.userService.handleGetCurrentUser();
        return ResponseEntity.ok(Map.of("enabled", this.telegramService.isConfigured(),
                "linked", user.getTelegramChatId() != null));
    }

    @PostMapping("/link")
    @ApiMessage("Create a Telegram bot link")
    public ResponseEntity<Map<String, String>> link() throws IdInvalidException, PermissionException {
        return ResponseEntity.ok(Map.of("url", this.telegramService.createLink(this.userService.currentCandidate())));
    }

    @DeleteMapping
    @ApiMessage("Disconnect Telegram")
    public ResponseEntity<Void> unlink() throws IdInvalidException {
        this.telegramService.unlink(this.userService.handleGetCurrentUser());
        return ResponseEntity.ok().body(null);
    }
}
