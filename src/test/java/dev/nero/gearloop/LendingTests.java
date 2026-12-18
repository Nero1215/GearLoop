package dev.nero.gearloop;

import static org.assertj.core.api.Assertions.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.datasource.url=jdbc:h2:mem:gearlooptest;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000"})
class LendingTests {
 @Autowired TestRestTemplate http;
 @Autowired JdbcTemplate db;
 @Autowired ObjectMapper json;
 @Autowired LendingService service;
 @BeforeEach void reset(){db.update("DELETE FROM active_loans");db.update("DELETE FROM loans");}
 Map<String,Object> input(UUID key){return Map.of("requestId",key,"borrower","Alex Demo","dueDate",service.today().plusDays(3).toString());}
 ResponseEntity<JsonNode> post(String path,Object data){return http.postForEntity(path,data,JsonNode.class);}
 String path(long id){return "/api/assets/"+id+"/loans";}
 String back(long id,UUID loan){return path(id)+"/"+loan+"/return";}
 @Test void borrowThenReturnPreservesHistory(){
  UUID key=UUID.randomUUID();var result=post(path(1),input(key));assertThat(result.getStatusCode().value()).isEqualTo(201);
  assertThat(http.getForObject("/api/assets",JsonNode.class).get(0).get("activeLoanId").asText()).isEqualTo(key.toString());
  var returned=post(back(1,key),Map.of("requestId",UUID.randomUUID()));assertThat(returned.getStatusCode().value()).isEqualTo(200);
  assertThat(returned.getBody().get("returnedAt").isTextual()).isTrue();
  assertThat(http.getForObject(path(1),JsonNode.class).size()).isEqualTo(1);
  assertThat(db.queryForObject("SELECT count(*) FROM active_loans",Integer.class)).isZero();
 }
 @Test void exactBorrowRetryDoesNotDuplicate(){UUID key=UUID.randomUUID();post(path(1),input(key));var retry=post(path(1),input(key));assertThat(retry.getStatusCode().value()).isEqualTo(200);assertThat(retry.getBody().get("created").asBoolean()).isFalse();assertThat(db.queryForObject("SELECT count(*) FROM loans",Integer.class)).isEqualTo(1);}
 @Test void changedPayloadWithSameKeyIsConflict(){UUID key=UUID.randomUUID();post(path(1),input(key));var changed=new HashMap<>(input(key));changed.put("borrower","Other Demo");assertThat(post(path(1),changed).getStatusCode().value()).isEqualTo(409);}
 @Test void activeAssetCannotBeBorrowedTwice(){post(path(1),input(UUID.randomUUID()));assertThat(post(path(1),input(UUID.randomUUID())).getStatusCode().value()).isEqualTo(409);}
 @Test void invalidDatesAndNamesRejectWithoutWrites(){
  for(String due:List.of(service.today().minusDays(1).toString(),service.today().plusDays(15).toString(),"2026-02-30")){
   var data=new HashMap<>(input(UUID.randomUUID()));data.put("dueDate",due);assertThat(post(path(1),data).getStatusCode().value()).isEqualTo(400);
  }
  for(String name:List.of(" ","A","A\nB","x".repeat(81))){var data=new HashMap<>(input(UUID.randomUUID()));data.put("borrower",name);assertThat(post(path(1),data).getStatusCode().value()).isEqualTo(400);}
  assertThat(db.queryForObject("SELECT count(*) FROM loans",Integer.class)).isZero();
 }
 @Test void boundaryDatesAccepted(){var a=new HashMap<>(input(UUID.randomUUID()));a.put("dueDate",service.today().toString());assertThat(post(path(1),a).getStatusCode().value()).isEqualTo(201);a.put("requestId",UUID.randomUUID());a.put("dueDate",service.today().plusDays(14).toString());assertThat(post(path(2),a).getStatusCode().value()).isEqualTo(201);}
 @Test void unknownAssetsAndWrongLoanReturn404(){assertThat(post(path(999),input(UUID.randomUUID())).getStatusCode().value()).isEqualTo(404);UUID key=UUID.randomUUID();post(path(1),input(key));assertThat(post(back(2,key),Map.of("requestId",UUID.randomUUID())).getStatusCode().value()).isEqualTo(404);}
 @Test void malformedAndUnknownJsonRejected(){var data=new HashMap<>(input(UUID.randomUUID()));data.put("unexpected",true);assertThat(post(path(1),data).getStatusCode().value()).isEqualTo(400);assertThat(post(path(1),Map.of("borrower","Alex Demo")).getStatusCode().value()).isEqualTo(400);}
 @Test void concurrentBorrowersHaveOneWinner() throws Exception {
  try(var pool=Executors.newFixedThreadPool(4)){var calls=IntStream.range(0,8).<Callable<Integer>>mapToObj(i->()->post(path(1),input(UUID.randomUUID())).getStatusCode().value()).toList();var codes=new ArrayList<Integer>();for(var f:pool.invokeAll(calls))codes.add(f.get());assertThat(codes.stream().filter(c->c==201).count()).isEqualTo(1);assertThat(codes.stream().filter(c->c==409).count()).isEqualTo(7);}
  assertThat(db.queryForObject("SELECT count(*) FROM loans",Integer.class)).isEqualTo(1);
 }
 @Test void concurrentExactRetriesReuseLoan() throws Exception {UUID key=UUID.randomUUID();try(var pool=Executors.newFixedThreadPool(4)){var calls=IntStream.range(0,8).<Callable<Integer>>mapToObj(i->()->post(path(1),input(key)).getStatusCode().value()).toList();var codes=new ArrayList<Integer>();for(var f:pool.invokeAll(calls))codes.add(f.get());assertThat(codes.stream().filter(c->c==201).count()).isEqualTo(1);assertThat(codes.stream().filter(c->c==200).count()).isEqualTo(7);}}
 @Test void repeatedOldReturnCannotReturnNewLoan(){UUID old=UUID.randomUUID();post(path(1),input(old));var returned=post(back(1,old),Map.of("requestId",UUID.randomUUID())).getBody();UUID next=UUID.randomUUID();post(path(1),input(next));var repeat=post(back(1,old),Map.of("requestId",UUID.randomUUID()));assertThat(repeat.getStatusCode().value()).isEqualTo(200);assertThat(repeat.getBody()).isEqualTo(returned);assertThat(db.queryForObject("SELECT loan_id FROM active_loans WHERE asset_id=1",UUID.class)).isEqualTo(next);}
 @Test void concurrentReturnsOnlySetOneTimestamp() throws Exception {UUID key=UUID.randomUUID();post(path(1),input(key));try(var pool=Executors.newFixedThreadPool(4)){var calls=IntStream.range(0,6).<Callable<String>>mapToObj(i->()->{var r=post(back(1,key),Map.of("requestId",UUID.randomUUID()));assertThat(r.getStatusCode().value()).isEqualTo(200);return r.getBody().get("returnedAt").asText();}).toList();var times=new HashSet<String>();for(var f:pool.invokeAll(calls))times.add(f.get());assertThat(times).hasSize(1);}}
 @Test void overdueIsDerivedAndReturnedItemNotOverdue(){UUID key=UUID.randomUUID();post(path(1),input(key));db.update("UPDATE loans SET due_date=? WHERE id=?",service.today().minusDays(1),key);assertThat(http.getForObject("/api/assets",JsonNode.class).get(0).get("overdue").asBoolean()).isTrue();post(back(1,key),Map.of("requestId",UUID.randomUUID()));assertThat(http.getForObject("/api/assets",JsonNode.class).get(0).get("overdue").asBoolean()).isFalse();}
}
