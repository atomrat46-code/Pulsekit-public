package pulsekit;

import android.content.Context;
import android.net.Uri;
import android.provider.DocumentsContract;

/**
 * Avatar_Randomizer's Output tab, Fix (for a while): the files written into the wrong folder moved into the picked one.
 * A folder picked inside an allowed one ("…/tree/primary%3A.bck/document/primary%3A.bck%2Fkv%2Fai%2FRandomizer") had its address
 * taken for folders to make (ArtJava.subOf, before 1106): the avatar texts went into .bck/document/primary%3A.bck%2Fkv%2Fai%2FRandomizer.
 */
final class AvatarFolderFix {
    private AvatarFolderFix() {}

    static final String TITLE = "Fix: move the avatar files into the Output folder";

    /** The wrong folder's files (and folders) moved into the folder each address names; what was done, said. */
    static String fix(Context ctx, String... addresses) {
        int moved = 0, failed = 0, folders = 0;
        java.util.Set<String> done = new java.util.HashSet<String>();
        StringBuilder why = new StringBuilder();
        for (String v : addresses) {
            if (v == null) continue;
            v = v.trim();
            int t = v.indexOf("/tree/");
            if (!v.startsWith("content:") || t < 0) continue;
            int end = v.indexOf('/', t + "/tree/".length());
            if (end < 0 || !v.startsWith("/document/", end)) continue;
            String seg = v.substring(end + "/document/".length());
            int sl = seg.indexOf('/');
            if (sl >= 0) seg = seg.substring(0, sl);
            String tree = v.substring(0, end);
            if (seg.isEmpty() || !done.add(tree + "|" + seg)) continue;
            try {
                Uri treeUri = Uri.parse(tree);
                String rootId = DocumentsContract.getTreeDocumentId(treeUri);
                Uri root = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId);
                // .bck/Document (any case), and each folder in it: the misplaced files.
                Uri docDir = null;
                for (String[] k : kids(ctx, treeUri, root)) {
                    if (DocumentsContract.Document.MIME_TYPE_DIR.equals(k[2]) && "document".equalsIgnoreCase(k[1])) docDir = DocumentsContract.buildDocumentUriUsingTree(treeUri, k[0]);
                }
                if (docDir == null) continue;
                Uri target = Uri.parse(tree + "/document/" + seg);
                java.util.List<Uri> wrongs = new java.util.ArrayList<Uri>();
                for (String[] k : kids(ctx, treeUri, docDir)) if (DocumentsContract.Document.MIME_TYPE_DIR.equals(k[2])) wrongs.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, k[0]));
                for (Uri wrong : wrongs) {
                    folders++;
                    for (String[] k : kids(ctx, treeUri, wrong)) {
                        Uri child = DocumentsContract.buildDocumentUriUsingTree(treeUri, k[0]);
                        try {
                            if (DocumentsContract.moveDocument(ctx.getContentResolver(), child, wrong, target) != null) moved++;
                            else failed++;
                        } catch (Exception ex) {
                            failed++;
                            if (why.length() == 0) why.append(ex.getMessage());
                        }
                    }
                    if (kids(ctx, treeUri, wrong).isEmpty()) DocumentsContract.deleteDocument(ctx.getContentResolver(), wrong);
                }
                // The wrong folder gone once empty.
                if (kids(ctx, treeUri, docDir).isEmpty()) DocumentsContract.deleteDocument(ctx.getContentResolver(), docDir);
            } catch (Throwable ex) {
                failed++;
                if (why.length() == 0) why.append(ex);
            }
        }
        // The folders' look-ups kept by ArtJava made again (a folder deleted here).
        ArtJava.DIRS.clear();
        if (folders == 0) return "Nothing to fix: no \"Document\" folder with folders in it found in the allowed folder";
        return "Fix: " + moved + " file" + (moved == 1 ? "" : "s") + " moved into the Output folder" + (failed > 0 ? "; " + failed + " could not be moved" + (why.length() > 0 ? " (" + why + ")" : "") : "");
    }

    /** Whether a document is there (its row can be read). */
    static boolean exists(Context ctx, Uri doc) {
        try (android.database.Cursor c = ctx.getContentResolver().query(doc, new String[] {DocumentsContract.Document.COLUMN_DOCUMENT_ID}, null, null, null)) {
            return c != null && c.moveToFirst();
        } catch (Throwable ex) {
            return false;
        }
    }

    /** A folder's children: {document id, name}. */
    static java.util.List<String[]> kids(Context ctx, Uri treeUri, Uri dir) {
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        Uri q = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, DocumentsContract.getDocumentId(dir));
        try (android.database.Cursor c = ctx.getContentResolver().query(q, new String[] {DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null)) {
            while (c != null && c.moveToNext()) out.add(new String[] {c.getString(0), c.getString(1), c.getString(2)});
        } catch (Exception ignored) {
            // none read
        }
        return out;
    }
}
