package com.domiaffaire.api.mappers;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.entities.*;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

/** Conversions des comptes, fichiers, consultations, discussions, packs et échéances. */
@Service
public class Mapper {
    public UserDTO fromUserToUserDTO(User user){
        UserDTO userDTO = new UserDTO();
        BeanUtils.copyProperties(user,userDTO);
        return userDTO;
    }

    public User fromUserDTOtoUser(UserDTO userDTO){
        User user = new User();
        BeanUtils.copyProperties(userDTO,user);
        return user;
    }

    public ClientDTO fromUserToClientDTO(User user){
        ClientDTO clientDTO = new ClientDTO();
        BeanUtils.copyProperties(user,clientDTO);
        return clientDTO;
    }

    public AccountantDTO fromUserToAccountantDTO(User user){
        AccountantDTO comptableDTO = new AccountantDTO();
        BeanUtils.copyProperties(user,comptableDTO);
        return comptableDTO;
    }

    public AdminDTO fromUserToAdminDTO(User user){
        AdminDTO adminDTO = new AdminDTO();
        BeanUtils.copyProperties(user,adminDTO);
        return adminDTO;
    }

    public FileDTO fromFileToFileDTO(File file){
        FileDTO fileDTO = new FileDTO();
        BeanUtils.copyProperties(file,fileDTO);
        return fileDTO;
    }

    public File fromFileDTOToFile(FileDTO fileDTO){
        File file = new File();
        BeanUtils.copyProperties(fileDTO,file);
        return file;
    }

    public ConsultationRequestDTO fromConsultationRequestToConsultationRequestDTO(ConsultationRequest consultationRequest){
        ConsultationRequestDTO consultationRequestDTO = new ConsultationRequestDTO();
        BeanUtils.copyProperties(consultationRequest,consultationRequestDTO);
        return consultationRequestDTO;
    }

    public ConsultationRequest fromConsultationRequestDTOToConsultationRequest(ConsultationRequestDTO consultationRequestDTO){
        ConsultationRequest consultationRequest = new ConsultationRequest();
        BeanUtils.copyProperties(consultationRequestDTO,consultationRequest);
        return consultationRequest;
    }

    public ChatDTO fromChatToChatDTO(Chat chat){
        ChatDTO chatDTO = new ChatDTO();
        BeanUtils.copyProperties(chat,chatDTO);
        return chatDTO;
    }

    public PackDTO fromPackToPackDTO(Pack pack){
        PackDTO packDTO = new PackDTO();
        BeanUtils.copyProperties(pack,packDTO);
        return packDTO;
    }

    public DeadlineDTO fromDeadlineToDeadlineDTO(Deadline deadline){
        DeadlineDTO deadlineDTO = new DeadlineDTO();
        BeanUtils.copyProperties(deadline,deadlineDTO);
        return deadlineDTO;
    }

    public Deadline fromDeadlineDTOToDeadline(DeadlineDTO deadlineDTO){
        Deadline deadline = new Deadline();
        BeanUtils.copyProperties(deadlineDTO,deadline);
        return deadline;
    }

}
