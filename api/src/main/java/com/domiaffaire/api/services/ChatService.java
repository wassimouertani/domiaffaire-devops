package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.ChatDTO;
import com.domiaffaire.api.dto.ChatMessage;
import com.domiaffaire.api.entities.Chat;
import com.domiaffaire.api.entities.Message;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.exceptions.ChatNotFoundException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.ChatRepository;
import com.domiaffaire.api.repositories.MessageRepository;
import com.domiaffaire.api.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** Discussions entre un client et un comptable. */
@Service
@RequiredArgsConstructor
public class ChatService {
    private static final String CHAT_NOT_FOUND = "Chat not found";

    private final ChatRepository chatRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final UtilisateurConnecte utilisateurConnecte;
    private final Mapper mapper;

    public ChatMessage sendMessage(String chatId, ChatMessage chatMessage) throws ChatNotFoundException, UserNotFoundException {
        Chat chat = chatRepository.findById(chatId).orElseThrow(() -> new ChatNotFoundException(CHAT_NOT_FOUND));
        User auteur = utilisateurConnecte.get();
        Message message = new Message();
        message.setContent(chatMessage.getMessage());
        message.setSender(auteur);
        message.setChat(chat);
        chat.getMessages().add(message);
        messageRepository.save(message);
        chatRepository.save(chat);
        return chatMessage;
    }

    public ChatDTO createChat(String clientId, String accountantId) throws UserNotFoundException {
        User client = userRepository.findById(clientId).orElseThrow(() -> new UserNotFoundException("Client not found"));
        User comptable = utilisateurConnecte.get();
        Chat chat = new Chat();
        chat.setAccountant(comptable);
        chat.setClient(client);
        chatRepository.save(chat);
        return mapper.fromChatToChatDTO(chat);
    }

    /** Discussion existante entre ce client et ce comptable, sinon une nouvelle. */
    public ChatDTO trouverOuCreer(String clientId, String accountantId) throws UserNotFoundException {
        ChatDTO existante = null;
        for (Chat chat : chatRepository.findAll()) {
            if (chat.getClient().getId().equals(clientId) && chat.getAccountant().getId().equals(accountantId)) {
                existante = mapper.fromChatToChatDTO(chat);
            }
        }
        return existante != null ? existante : createChat(clientId, accountantId);
    }

    public List<ChatDTO> getAllChatsByAuthenticatedUserClient() throws UserNotFoundException {
        User user = utilisateurConnecte.get();
        return versDto(chatRepository.findAllByAccountantIsOrClientIs(user, user));
    }

    public List<ChatDTO> getAllChatsByAuthenticatedUserAccountant() throws UserNotFoundException {
        return versDto(chatRepository.findAllByAccountantIs(utilisateurConnecte.get()));
    }

    private List<ChatDTO> versDto(List<Chat> chats) {
        return chats.stream().map(mapper::fromChatToChatDTO).toList();
    }

    public List<Message> getAllMessagesByChat(String id) {
        return chatRepository.findById(id).orElseThrow().getMessages();
    }

    public ChatDTO getChatById(String id) throws ChatNotFoundException {
        return mapper.fromChatToChatDTO(chatRepository.findById(id).orElseThrow(() -> new ChatNotFoundException(CHAT_NOT_FOUND)));
    }
}
