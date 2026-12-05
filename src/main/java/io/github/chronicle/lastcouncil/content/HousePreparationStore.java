package io.github.chronicle.lastcouncil.content;

import com.google.gson.Gson;
import io.github.chronicle.core.books.BookConfig;
import io.github.chronicle.core.persistence.AtomicDataFile;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Set;

public final class HousePreparationStore {
    private static final Gson JSON=new Gson();
    private final AtomicDataFile file;

    public HousePreparationStore(Path root) {
        file=new AtomicDataFile(root.resolve("preparation.json"),128*1024);
    }

    public HousePreparation load() throws IOException {
        byte[] bytes=file.load();
        if(bytes==null)return null;
        try {
            var root=BookConfig.strictObject(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
            if(!root.keySet().equals(Set.of("revision","seed","rosterRevision","officeRevision","catalogue","drafts","candidates")))
                throw new IllegalArgumentException("Unexpected preparation fields.");
            return JSON.fromJson(root,HousePreparation.class);
        } catch(RuntimeException failure) {
            throw new IOException("Invalid House preparation data.",failure);
        }
    }

    public void verifyUnchanged() throws IOException {file.verifyUnchanged();}

    public void save(HousePreparation state) throws IOException {
        file.save(JSON.toJson(state).getBytes(StandardCharsets.UTF_8));
    }
}
