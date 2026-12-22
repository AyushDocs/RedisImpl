package requests;

import org.junit.jupiter.api.Test;
import requests.model.Command;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandRegistryTest {

    @MasterCommandComponent
    @requests.Command("COMPONENTTESTMASTER")
    static final class MasterComponentHandler implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new PingRequest();
        }
    }

    @Component(value = "COMPONENTTESTSLAVE", contexts = CommandContext.SLAVE)
    static final class DirectComponentHandler implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new PingRequest();
        }
    }

    @Test
    void discoversClassLevelCommandServicesForEveryRequestContext() {
        assertTrue(CommandRegistry.find(CommandContext.MASTER, Command.of("GEOADD")).isPresent());
        assertTrue(CommandRegistry.find(CommandContext.SLAVE, Command.of("GET")).isPresent());
        assertTrue(CommandRegistry.find(
                CommandContext.SUBSCRIBER, Command.of("SUBSCRIBE")).isPresent());
        assertTrue(CommandRegistry.find(
                CommandContext.REPLICATION, Command.of("REPLCONF")).isPresent());
        assertTrue(CommandRegistry.find(CommandContext.AOF, Command.of("SET")).isPresent());
        assertTrue(CommandRegistry.find(
                CommandContext.MASTER, Command.of("NOTIMPLEMENTED")).isEmpty());
    }

    @Test
    void inheritsContextsFromComponentAnnotationsAndAllowsOverrides() {
        assertTrue(CommandRegistry.find(CommandContext.MASTER, Command.of("GET")).isPresent());
        assertTrue(CommandRegistry.find(CommandContext.SLAVE, Command.of("GET")).isPresent());
        assertTrue(CommandRegistry.find(CommandContext.SUBSCRIBER, Command.of("QUIT")).isPresent());
        assertTrue(CommandRegistry.find(CommandContext.SLAVE, Command.of("QUIT")).isPresent());

        assertTrue(CommandRegistry.find(
                CommandContext.MASTER, Command.of("SUBSCRIBE")).isPresent());
        assertTrue(CommandRegistry.find(
                CommandContext.SUBSCRIBER, Command.of("SUBSCRIBE")).isPresent());
        assertTrue(CommandRegistry.find(
                CommandContext.SUBSCRIBER, Command.of("PING")).isPresent());
        assertTrue(CommandRegistry.find(
                CommandContext.MASTER, Command.of("UNSUBSCRIBE")).isEmpty());

        assertTrue(CommandRegistry.find(
                CommandContext.REPLICATION, Command.of("DEL")).isPresent());
        assertTrue(CommandRegistry.find(CommandContext.AOF, Command.of("DEL")).isPresent());
    }

    @Test
    void resolvesMetaAndDirectComponentValuesAsFallback() {
        assertTrue(CommandRegistry.find(
                CommandContext.MASTER, Command.of("COMPONENTTESTMASTER")).isPresent());
        assertTrue(CommandRegistry.find(
                CommandContext.SLAVE, Command.of("COMPONENTTESTMASTER")).isEmpty());
        assertTrue(CommandRegistry.find(
                CommandContext.SLAVE, Command.of("COMPONENTTESTSLAVE")).isPresent());
    }

    @Test
    void dynamicallyCreatesCommandValuesWithoutEnumEntries() {
        Command command = Command.getCommandByName("future-command");

        assertEquals("FUTURE-COMMAND", command.getName());
        assertEquals(Command.of("FUTURE-COMMAND"), command);
    }
}
