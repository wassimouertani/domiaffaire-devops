package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.SignupRequest;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.exceptions.WrongCodeAccountantException;
import com.domiaffaire.api.repositories.UserRepository;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
public class AuthServiceImpl implements AuthService{
    private final UserRepository userRepository;
    private final String accountantSignupCode;

    public AuthServiceImpl(UserRepository userRepository,
                           @Value("${ACCOUNTANT_SIGNUP_CODE:}") String accountantSignupCode) {
        this.userRepository = userRepository;
        this.accountantSignupCode = accountantSignupCode;
    }

    @Override
    public User createUser(SignupRequest signupRequest, byte[] imageBytes) throws WrongCodeAccountantException {
        if (signupRequest.getRole().equals(UserRole.CLIENT.toString())) {
            User client = new User();
            client.setEmail(signupRequest.getEmail());
            client.setFirstName(signupRequest.getFirstName());
            client.setLastName(signupRequest.getLastName());
            client.setPwd(new BCryptPasswordEncoder().encode(signupRequest.getPwd()));
            client.setImage(imageBytes);
            client.setPhoneNumber(signupRequest.getPhoneNumber());
            client.setBirthDate(signupRequest.getBirthDate());
            client.setUserRole(UserRole.CLIENT);
            client.setEnabled(true);
            User createdClient = userRepository.save(client);
            User createdUser = new User();
            BeanUtils.copyProperties(createdClient, createdUser);
            return createdUser;
        } else if (signupRequest.getRole().equals(UserRole.ACCOUNTANT.toString())) {
            User comptable = new User();
            comptable.setEmail(signupRequest.getEmail());
            comptable.setFirstName(signupRequest.getFirstName());
            comptable.setLastName(signupRequest.getLastName());
            comptable.setPwd(new BCryptPasswordEncoder().encode(signupRequest.getPwd()));
            comptable.setImage(imageBytes);
            comptable.setPhoneNumber(signupRequest.getPhoneNumber());
            comptable.setUserRole(UserRole.ACCOUNTANT);
            comptable.setEnabled(true);
            if (isAccountantCodeValid(signupRequest.getCode())) {
                User createdAccountant = userRepository.save(comptable);
                User createdUser = new User();
                BeanUtils.copyProperties(createdAccountant, createdUser);
                return createdUser;
            } else {
                throw new WrongCodeAccountantException("Code accountant does not match");
            }
        } else {
            return null;
        }
    }

    /**
     * Code lu dans la variable ACCOUNTANT_SIGNUP_CODE. Variable vide ou absente : toute inscription comptable est
     * refusée. MessageDigest.isEqual compare en temps constant (le temps de réponse ne renseigne pas sur le code).
     */
    private boolean isAccountantCodeValid(String receivedCode) {
        if (accountantSignupCode.isBlank() || receivedCode == null) {
            return false;
        }
        return MessageDigest.isEqual(accountantSignupCode.getBytes(StandardCharsets.UTF_8),
                receivedCode.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public boolean hasUserWithEmail(String email) {
        return userRepository.findFirstByEmail(email).isPresent();
    }



}
