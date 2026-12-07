package it.antoniogiudice.ktm690dash;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

public final class DashUpdateFile extends ContentProvider {
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return DashUpdates.APK_TYPE; }
    private File file(Uri uri) throws FileNotFoundException {
        if (!("/" + DashUpdates.FILE).equals(uri.getPath())) throw new FileNotFoundException();
        File file = new File(getContext().getCacheDir(), DashUpdates.FILE);
        if (!file.isFile()) throw new FileNotFoundException();
        return file;
    }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri, String[] projection, String sel, String[] args, String order) {
        if (projection == null) projection = new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor results = new MatrixCursor(projection);
        try {
            File f = file(uri);
            MatrixCursor.RowBuilder row = results.newRow();
            for (String column : projection)
                row.add(OpenableColumns.DISPLAY_NAME.equals(column) ? f.getName() :
                        OpenableColumns.SIZE.equals(column) ? f.length() : null);
        } catch (FileNotFoundException ignored) {}
        return results;
    }
    @Override public Uri insert(Uri uri, ContentValues vals) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues vals, String sel, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String sel, String[] args) { throw new UnsupportedOperationException(); }
}