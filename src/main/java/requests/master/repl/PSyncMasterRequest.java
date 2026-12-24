package requests.master.repl;

import conf.ConfigurationManager;
import conf.MasterConfiguration;
import core.Replica;
import repository.RdbCodec;
import repository.RepositoryManager;
import requests.AbstractRequest;
import requests.model.Client;
import requests.model.Command;
import requests.model.Response;
import service.CommandExecutor;
import service.MasterReplicationHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static util.RespConstants.*;

public class PSyncMasterRequest extends AbstractRequest {
    private final MasterConfiguration configuration;
    private byte[] rdbBytes;

    public PSyncMasterRequest() {
        super(Command.of("PSYNC"));
        ConfigurationManager configurationManager = ConfigurationManager.getInstance();
        this.configuration = (MasterConfiguration) configurationManager.getConfiguration();
    }

    @Override
    public void execute(Client client) throws IOException {
        CommandExecutor.getInstance().lock();
        try {
            super.execute(client);
        } finally {
            CommandExecutor.getInstance().unlock();
        }
    }

    @Override
    public Response doExecute() throws IOException {
        rdbBytes = RdbCodec.encode(RepositoryManager.getInstance().saveSnapshot());
        String response = FULL_RESYNC + " " + configuration.getMasterReplId() + " 0" + CRLF;
        return new Response(response);
    }

    @Override
    public void postExecute(Client client) throws IOException {
        // NOTE: DOLLAR + int would be numeric char addition, not concatenation.
        byte[] header = (DOLLAR.toString() + rdbBytes.length + CRLF).getBytes(StandardCharsets.UTF_8);

        byte[] data = new byte[header.length + rdbBytes.length];
        System.arraycopy(header, 0, data, 0, header.length);
        System.arraycopy(rdbBytes, 0, data, header.length, rdbBytes.length);
        client.write(data);

        // Still under the same lock as snapshot creation and RDB write: no
        // command can commit between the snapshot and replica registration.
        configuration.addReplica(new Replica(client));

        MasterReplicationHandler handler = MasterReplicationHandler.getInstance();
        if (!handler.isRunning()) handler.start();
    }
}
