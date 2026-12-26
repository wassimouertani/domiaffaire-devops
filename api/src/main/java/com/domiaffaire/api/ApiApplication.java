package com.domiaffaire.api;

import com.domiaffaire.api.entities.Room;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.repositories.RoomRepository;
import com.domiaffaire.api.repositories.UserRepository;
import com.domiaffaire.api.services.DeadlineServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@SpringBootApplication
public class ApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApiApplication.class, args);
	}

	@Bean
	CommandLineRunner start(UserRepository userRepository, RoomRepository roomRepository, DeadlineServiceImpl service){
		return args -> {
//			User admin = new User();
//			admin.setEnabled(true);
//			admin.setEmail("admin@gmail.com");
//			admin.setPwd(new BCryptPasswordEncoder().encode(System.getenv("ADMIN_PASSWORD")));
//			admin.setName("Admin DomiAffaire");
//			admin.setUserRole(UserRole.ADMIN);
//			userRepository.save(admin);
			// Sample CSV data
			String data = "665f9cfea7c36f32c7c95e2a,8,\"Projecteur,Tableau\"\n" +
					"665f9d1fa7c36f32c7c95e2b,9,\"Projecteur,Tableau,Conférence Vidéo\"\n" +
					"665f9d41a7c36f32c7c95e2c,4,\"Projecteur,Tableau,Ordinateur Portable\"\n" +
					"665f9d5ca7c36f32c7c95e2d,6,\"Projecteur,Tableau,Conférence Vidéo\"\n" +
					"665f9d7da7c36f32c7c95e2e,6,\"Tableau,Ordinateur Portable\"\n" +
					"666317ca30bccc70aebb1770,20,\"Tableau,Conférence Vidéo,Projecteur\"";

			// Split data into lines
			List<String> lines = Arrays.asList(data.split("\n"));

			// Parse each line and create Room objects
			List<Room> rooms = lines.stream().map(line -> {
				String[] parts = line.split(",");
				String id = parts[0];
				int nbrPlaces = Integer.parseInt(parts[1]);
				List<String> equipments = Arrays.asList(parts[2].replace("\"", "").split(","));

				return Room.builder()
						.id(id)
						.nbrPlaces(nbrPlaces)
						.equipments(equipments)
						.build();
			}).collect(Collectors.toList());

			// Save all rooms to the repository
			roomRepository.saveAll(rooms);

			service.checkDeadlines();
		};
	}

}
