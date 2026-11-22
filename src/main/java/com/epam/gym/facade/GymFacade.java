package com.epam.gym.facade;

import com.epam.gym.model.Trainee;
import com.epam.gym.model.Trainer;
import com.epam.gym.model.Training;
import com.epam.gym.service.TraineeService;
import com.epam.gym.service.TrainerService;
import com.epam.gym.service.TrainingService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.logging.Logger;

@Component
public class GymFacade {
    private static final Logger LOG = Logger.getLogger(GymFacade.class.getName());
    private final TraineeService traineeService;
    private final TrainerService trainerService;
    private final TrainingService trainingService;

    public GymFacade(TraineeService traineeService, TrainerService trainerService,
                     TrainingService trainingService) {
        this.traineeService = traineeService;
        this.trainerService = trainerService;
        this.trainingService = trainingService;
    }

    public Trainee createTrainee(Trainee trainee) {
        var result = traineeService.create(trainee);
        LOG.info("Trainee created: id=" + result.getUserId());
        return result;
    }

    public Trainee findTraineeById(Long id) {
        return traineeService.findById(id);
    }

    public List<Trainee> findAllTrainees() {
        return traineeService.findAll();
    }

    public Trainee updateTrainee(Trainee trainee) {
        var result = traineeService.update(trainee);
        LOG.info("Trainee updated: id=" + result.getUserId());
        return result;
    }

    public void deleteTraineeById(Long id) {
        traineeService.deleteById(id);
        LOG.info("Trainee deleted: id=" + id);
    }

    public Trainer createTrainer(Trainer trainer) {
        var result = trainerService.create(trainer);
        LOG.info("Trainer created: id=" + result.getUserId());
        return result;
    }

    public Trainer findTrainerById(Long id) {
        return trainerService.findById(id);
    }

    public List<Trainer> findAllTrainers() {
        return trainerService.findAll();
    }

    public Trainer updateTrainer(Trainer trainer) {
        var result = trainerService.update(trainer);
        LOG.info("Trainer updated: id=" + result.getUserId());
        return result;
    }

    public Training createTraining(Training training) {
        var result = trainingService.create(training);
        LOG.info("Training created: id=" + result.getId());
        return result;
    }

    public Training findTrainingById(Long id) {
        return trainingService.findById(id);
    }

    public List<Training> findAllTrainings() {
        return trainingService.findAll();
    }
}
