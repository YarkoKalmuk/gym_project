package com.epam.gym;

import com.epam.gym.config.AppConfig;
import com.epam.gym.facade.GymFacade;
import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import com.epam.gym.model.TrainingType;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.LocalDate;
import java.util.logging.Logger;

public class GymApplication {
    private static final Logger LOG = Logger.getLogger(GymApplication.class.getName());
    public static void main(String[] args) {
        LOG.info("Starting Gym CRM demo");
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            var gym = context.getBean(GymFacade.class);
            System.out.printf("Loaded from CSV: %d trainees, %d trainers, %d trainings%n",
                    gym.findAllTrainees().size(), gym.findAllTrainers().size(), gym.findAllTrainings().size());

            var trainee = new Trainee();
            trainee.setFirstName("Demo");
            trainee.setLastName("Member");
            trainee.setActive(true);
            gym.createTrainee(trainee);

            var type = new TrainingType();
            type.setName("Fitness");
            var trainer = new Trainer();
            trainer.setFirstName("Demo");
            trainer.setLastName("Coach");
            trainer.setSpecialization(type);
            trainer.setActive(true);
            gym.createTrainer(trainer);
            System.out.printf("Created trainee %s and trainer %s%n", trainee.getUsername(), trainer.getUsername());

            // Use separate update objects because stored entities are mutable references.
            var traineeUpdate = new Trainee();
            traineeUpdate.setUserId(trainee.getUserId());
            traineeUpdate.setFirstName(trainee.getFirstName());
            traineeUpdate.setLastName(trainee.getLastName());
            traineeUpdate.setActive(true);
            traineeUpdate.setAddress("10 Demo Street");
            gym.updateTrainee(traineeUpdate);

            var trainerUpdate = new Trainer();
            trainerUpdate.setUserId(trainer.getUserId());
            trainerUpdate.setFirstName(trainer.getFirstName());
            trainerUpdate.setLastName(trainer.getLastName());
            trainerUpdate.setActive(true);
            trainerUpdate.setSpecialization(type);
            gym.updateTrainer(trainerUpdate);

            var training = new Training();
            training.setTraineeId(trainee.getUserId());
            training.setTrainerId(trainer.getUserId());
            training.setName("Demo workout");
            training.setType(type);
            training.setDate(LocalDate.now());
            training.setDurationMinutes(45);
            gym.createTraining(training);
            System.out.printf("Selected trainee address: %s%n",
                    gym.findTraineeById(trainee.getUserId()).getAddress());
            System.out.printf("Selected trainer: %s%n", gym.findTrainerById(trainer.getUserId()).getUsername());
            System.out.printf("Selected training: %s (%d minutes)%n",
                    gym.findTrainingById(training.getId()).getName(), training.getDurationMinutes());

            var temporary = new Trainee();
            temporary.setFirstName("Temporary");
            temporary.setLastName("Member");
            gym.createTrainee(temporary);
            gym.deleteTraineeById(temporary.getUserId());
            System.out.println("Created and deleted a temporary trainee. Demo complete.");
        } catch (RuntimeException exception) {
            // Details remain available to the caller; avoid logging data from exception messages.
            LOG.severe("Gym CRM demo failed");
            throw exception;
        }
        LOG.info("Gym CRM demo finished; context closed");
    }
}
