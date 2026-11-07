package com.icesi.mocks;

import com.icesi.exception.*;
import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.service.impl.SavingsPlanServiceImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("M6: creación, privacidad y progreso de planes")
class SavingsPlanServiceImplTest {
 @Mock ISavingsPlanRepository plans;
 @Mock IPlanParticipantRepository members;
 @Mock IPlanContributionRepository contributions;
 @Mock IAccessAccountRepository accounts;
 @InjectMocks SavingsPlanServiceImpl service;
 AccessAccount owner=AccessAccount.builder().id(2L).fullName("Owner").build();
 SavingsPlan input(){return SavingsPlan.builder().name("Viaje").targetAmount(new BigDecimal("100000")).targetDate(LocalDate.now(ZoneId.of("America/Bogota")).plusDays(1)).shared('S').build();}
 @Test @DisplayName("CA-01: crea propietario accepted e ignora campos de control")
 void createOwner(){
  when(accounts.findById(2L)).thenReturn(Optional.of(owner));
  when(plans.save(any())).thenAnswer(i->{SavingsPlan p=i.getArgument(0);p.setId(1L);return p;});
  var p=input();p.setId(99L);p.setStatus('R');
  var result=service.create(2L,p);
  assertEquals(1L,result.getId());assertEquals('A',result.getStatus());assertSame(owner,result.getOwner());
  verify(members).save(argThat(m->m.getPlan()==result&&m.getAccessAccount()==owner&&"accepted".equals(m.getStatus())));
 }
 @Test @DisplayName("CA-02/33: rechaza campos y calendario inválidos")
 void invalidCreation(){var p=input();p.setTargetDate(LocalDate.now(ZoneId.of("America/Bogota")).minusDays(1));assertThrows(ValidationException.class,()->service.create(2L,p));verifyNoInteractions(plans,members);}
 @Test @DisplayName("CA-06: ajeno no obtiene detalle ni progreso")
 void invisible(){when(plans.findVisibleById(1L,3L)).thenReturn(Optional.empty());assertThrows(EntityNotFoundException.class,()->service.findById(3L,1L));assertThrows(EntityNotFoundException.class,()->service.getProgress(3L,1L));}
 @Test @DisplayName("CA-07/08: avance 50.00 y meta individual nula")
 void progress(){var p=input();p.setId(1L);when(plans.findVisibleById(1L,2L)).thenReturn(Optional.of(p));when(contributions.sumActiveByPlanId(1L)).thenReturn(new BigDecimal("50000"));when(contributions.sumActiveByParticipantForPlan(1L)).thenReturn(List.of());when(members.findByPlanId(1L)).thenReturn(List.of(PlanParticipant.builder().id(7L).build()));var result=service.getProgress(2L,1L);assertEquals(new BigDecimal("50.00"),result.percentage());assertNull(result.participants().get(0).percentage());assertEquals(0,result.participants().get(0).accumulatedAmount().signum());}

}
