package lv.bootcamp.shelter.service;

import lv.bootcamp.shelter.client.NotificationClient;
import lv.bootcamp.shelter.dto.AdoptionRequest;
import lv.bootcamp.shelter.dto.AnimalCreateRequest;
import lv.bootcamp.shelter.dto.AnimalResponse;
import lv.bootcamp.shelter.model.Animal;
import lv.bootcamp.shelter.model.AnimalStatus;
import lv.bootcamp.shelter.model.AnimalType;
import lv.bootcamp.shelter.repository.AnimalRepository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Task: Service-layer tests with Mockito.
 *
 * Use @Mock, @InjectMocks, stubbing, verify(), and ArgumentCaptor.
 * Write Arrange-Act-Assert for each method.
 */
@ExtendWith(MockitoExtension.class)
class AnimalServiceTest {

    @Mock
    private AnimalRepository animalRepository;

    @Mock
    private NotificationClient notificationClient;

    @Captor
    private ArgumentCaptor<List<Long>> animalIdsCaptor;

    @InjectMocks
    private AnimalService animalService;

    @Test
    void create_shouldSaveAnimalWithAvailableStatus() {

        AnimalCreateRequest request = new AnimalCreateRequest("Rex", AnimalType.DOG, "Laika", 5, "Good dog.");
        Animal savedAnimal = new Animal(1L, "Rex", AnimalType.DOG, "Laika", 5, "Good dog.", AnimalStatus.AVAILABLE);
        when(animalRepository.save(any(Animal.class)))
                .thenReturn(savedAnimal);

        AnimalResponse animal = animalService.create(request);

        assertThat(animal)
                .extracting(
                        AnimalResponse::id,
                        AnimalResponse::name,
                        AnimalResponse::status)
                .containsExactly(1L, "Rex", AnimalStatus.AVAILABLE);

        ArgumentCaptor<Animal> animalCaptor = ArgumentCaptor.forClass(Animal.class);
        verify(animalRepository).save(animalCaptor.capture());
        assertThat(animalCaptor.getValue().getStatus())
                .isEqualTo(AnimalStatus.AVAILABLE);
    }

    @Test
    void findById_shouldThrowWhenAnimalNotFound() {

        Optional<Animal> emptyOptAnimal = Optional.empty();
        when(animalRepository.findById(99L))
                .thenReturn(emptyOptAnimal);

        assertThatThrownBy(() -> animalService.findById(99L))
                .isInstanceOf(AnimalNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void adopt_shouldChangeStatusAndSendNotification() {

        Animal animal = new Animal(1L, "Rex", AnimalType.DOG, "Laika", 5, "Good dog.", AnimalStatus.AVAILABLE);
        when(animalRepository.findById(1L))
                .thenReturn(Optional.of(animal));

        when(animalRepository.save(any(Animal.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AdoptionRequest request = new AdoptionRequest(1L, null, "john@example.com");
        AnimalResponse response = animalService.adopt(request);

        assertThat(response.status())
                .isEqualTo(AnimalStatus.ADOPTED);

        verify(notificationClient)
                .sendAdoptionNotification(
                        1L,
                        "Rex",
                        "john@example.com");

    }

    @Test
    void adopt_shouldThrowWhenAnimalAlreadyAdopted() {

        Animal animal = new Animal(1L, "Rex", AnimalType.DOG, "Laika", 5, "Good dog.", AnimalStatus.ADOPTED);
        when(animalRepository.findById(1L))
                .thenReturn(Optional.of(animal));

        AdoptionRequest request = new AdoptionRequest(1L, null, "john@example.com");
        assertThatThrownBy(
                () -> animalService.adopt(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADOPTED");
        verifyNoInteractions(notificationClient);
    }

    @Test
    void reserveMultiple_shouldNotifyWithReservedIds() {

        Animal firstAnimal = new Animal(1L, "Rex", AnimalType.DOG, "Laika", 5, "Good dog.", AnimalStatus.AVAILABLE);
        Animal secondAnimal = new Animal(2L, "Mimi", AnimalType.CAT, "Persian", 3, "Calm cat.", AnimalStatus.AVAILABLE);
        when(animalRepository.findAllById(List.of(1L, 2L)))
                .thenReturn(List.of(firstAnimal, secondAnimal));
        when(animalRepository.save(any(Animal.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<AnimalResponse> responses = animalService.reserveMultiple(List.of(1L, 2L));

        assertThat(responses)
                .extracting(AnimalResponse::status)
                .containsExactly(AnimalStatus.RESERVED, AnimalStatus.RESERVED);

        verify(notificationClient)
                .sendBulkStatusNotification(animalIdsCaptor.capture(), eq("RESERVED"));
        assertThat(animalIdsCaptor.getValue())
                .containsExactly(1L, 2L);
    }
}
