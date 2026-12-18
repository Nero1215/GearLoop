package dev.nero.gearloop;

import static dev.nero.gearloop.Contracts.*;
import java.util.*;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class LendingController {
    private final LendingService service;
    public LendingController(LendingService service) { this.service=service; }
    @GetMapping("/config") Map<String,Object> config() { return Map.of("today",service.today(),"maxDueDate",service.today().plusDays(14)); }
    @GetMapping("/assets") List<Asset> assets() { return service.assets(); }
    @GetMapping("/assets/{id}/loans") List<Loan> loans(@PathVariable long id) { return service.history(id); }
    @PostMapping("/assets/{id}/loans") ResponseEntity<Result> borrow(@PathVariable long id,@Valid @RequestBody Borrow input) {
        Result result=service.borrow(id,input);
        return ResponseEntity.status(result.created()?201:200).body(result);
    }
    @PostMapping("/assets/{id}/loans/{loanId}/return") Loan giveBack(@PathVariable long id,@PathVariable UUID loanId,@Valid @RequestBody Return input) {
        return service.giveBack(id,loanId,input);
    }
}
