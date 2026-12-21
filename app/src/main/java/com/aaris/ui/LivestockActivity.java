package com.aaris.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.nfc.NfcAdapter;
import android.nfc.Tag;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.aaris.core.QrCodes;
import com.aaris.core.Result;
import com.aaris.data.entity.LivestockAnimal;
import com.aaris.security.Hashing;

import java.util.List;

/**
 * Livestock register (M06). Holding an NFC/RFID ear tag to the phone, or scanning its QR label,
 * opens that animal's record; the tag is the identifier, never an image-based guess.
 */
public class LivestockActivity extends RecordListActivity<LivestockAnimal> implements NfcAdapter.ReaderCallback {
    private static final String[] SEX = {"", "FEMALE", "MALE"};
    private static final String[] SEX_LABELS = {"Not recorded", "Female", "Male"};
    private static final String[] STATUS = {"ACTIVE", "SOLD", "DECEASED"};
    /** Boolean extra: open the QR scanner straight away. */
    public static final String EXTRA_SCAN = "scan";
    private NfcAdapter nfc;
    private String pendingRfid;
    private String pendingTag;

    private final ActivityResultLauncher<Intent> scanner = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            r -> onScanned(QrScanActivity.text(r.getResultCode(), r.getData())));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!redirected && savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_SCAN, false)) {
            scan();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "Scan QR tag").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1) {
            scan();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void scan() {
        scanner.launch(QrScanActivity.intent(this, "Hold the animal's QR ear tag or label inside the frame."));
    }

    private void onScanned(String text) {
        QrCodes.Parsed code = QrCodes.parse(text);
        if (code == null) {
            return;
        }
        if (code.kind != null && !QrCodes.ANIMAL.equals(code.kind)) {
            info("Not an animal tag", String.format(java.util.Locale.US, I18n.t("This AARIS label belongs to a %s (%s), not an animal."),
                    I18n.t(code.kind.toLowerCase(java.util.Locale.ROOT)), code.id));
            return;
        }
        if (code.id.length() > 40 || code.id.contains("\n") || code.id.contains("://")) {
            info("Not an animal tag", I18n.t("This QR code holds other content, not a tag number:") + "\n\n"
                    + (code.id.length() > 200 ? code.id.substring(0, 200) + "…" : code.id));
            return;
        }
        call(() -> Result.ok(new Object[]{s.livestock.findByCode(code)}), found -> {
            LivestockAnimal a = (LivestockAnimal) found[0];
            if (a != null) {
                onItemClick(a);
            } else if (canAdd()) {
                new AppDialog(this).setTitle(String.format(java.util.Locale.US, I18n.t("Unknown tag %s"), code.id))
                        .setMessage("No animal has this tag. Register a new animal with it?")
                        .setPositiveButton("Register", (d, w) -> {
                            pendingTag = code.id;
                            openForm(null);
                        })
                        .setNegativeButton("Cancel", null).show();
            } else {
                toast(String.format(java.util.Locale.US, I18n.t("No animal has tag %s."), code.id));
            }
        });
    }

    @Override
    protected String moduleCode() {
        return "M06";
    }

    @Override
    protected String screenTitle() {
        return "Livestock";
    }

    @Override
    protected List<LivestockAnimal> load() {
        return s.livestock.animals();
    }

    @Override
    protected void onLoaded(List<LivestockAnimal> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(I18n.t("Tap an animal for events, pedigree and its QR label. Scan QR tag (top bar) looks an animal up.") + " "
                + (nfc == null ? I18n.t("This phone has no NFC reader.")
                : nfc.isEnabled() ? I18n.t("You can also hold an NFC/RFID tag to the phone.")
                : I18n.t("Turn on NFC to look animals up by RFID tag too.")));
    }

    @Override
    protected String title(LivestockAnimal a) {
        return a.tagNumber + (a.species != null ? " · " + a.species : "") + (a.breed != null ? " (" + a.breed + ")" : "");
    }

    @Override
    protected String subtitle(LivestockAnimal a) {
        StringBuilder sb = new StringBuilder(a.status == null ? "ACTIVE" : a.status);
        if (a.sex != null) {
            sb.append(" · ").append(I18n.t(a.sex.toLowerCase(java.util.Locale.ROOT)));
        }
        if (a.birthDate != null) {
            sb.append(" · ").append(String.format(java.util.Locale.US, I18n.t("born %s"), a.birthDate));
        }
        if (a.rfidTag != null) {
            sb.append(" · RFID ").append(a.rfidTag);
        }
        return sb.toString();
    }

    @Override
    protected void onResume() {
        super.onResume();
        nfc = NfcAdapter.getDefaultAdapter(this);
        if (nfc != null && nfc.isEnabled()) {
            nfc.enableReaderMode(this, this, NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B
                    | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V | NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK, null);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (nfc != null) {
            nfc.disableReaderMode(this);
        }
    }

    @Override
    public void onTagDiscovered(Tag tag) {
        String uid = Hashing.hex(tag.getId()).toUpperCase(java.util.Locale.ROOT);
        LivestockAnimal a = s.livestock.findByRfid(uid);
        runOnUiThread(() -> {
            if (!alive()) {
                return;
            }
            if (a != null) {
                onItemClick(a);
            } else if (canAdd()) {
                new AppDialog(this).setTitle(String.format(java.util.Locale.US, I18n.t("Unknown tag %s"), uid))
                        .setMessage("No animal uses this tag. Register a new animal with it?")
                        .setPositiveButton("Register", (d, w) -> {
                            pendingRfid = uid;
                            openForm(null);
                        })
                        .setNegativeButton("Cancel", null).show();
            } else {
                toast(String.format(java.util.Locale.US, I18n.t("No animal uses tag %s."), uid));
            }
        });
    }

    @Override
    protected void onItemClick(LivestockAnimal a) {
        String pedigree = I18n.label("Sire:") + (a.sireTag == null ? I18n.t("unknown") : a.sireTag)
                + "\n" + I18n.label("Dam:") + (a.damTag == null ? I18n.t("unknown") : a.damTag)
                + (a.notes != null ? "\n\n" + a.notes : "");
        AlertDialog.Builder b = new AppDialog(this).setTitle(title(a))
                .setMessage(subtitle(a) + "\n\n" + pedigree)
                .setPositiveButton("Health and production events", (d, w) -> startActivity(
                        new Intent(this, AnimalEventsActivity.class)
                                .putExtra(AnimalEventsActivity.EXTRA_ANIMAL_ID, a.id)
                                .putExtra(AnimalEventsActivity.EXTRA_TITLE, a.tagNumber)))
                .setNegativeButton("QR label", (d, w) -> startActivity(QrLabelActivity.intent(this, QrCodes.ANIMAL, a.tagNumber,
                        (a.species == null ? "" : a.species) + (a.breed == null ? "" : " · " + a.breed))));
        if (canEdit()) {
            b.setNeutralButton("Edit", (d, w) -> openForm(a));
        }
        b.show();
    }

    @Override
    protected Form buildForm(LivestockAnimal a) {
        Form f = new Form(this)
                .text("tag", "Tag / ID number", true)
                .text("species", "Species (e.g. cattle, goat, sheep)", true)
                .text("breed", "Breed", false)
                .choice("sex", "Sex", SEX_LABELS, SEX)
                .date("birth", "Birth date", false)
                .text("sire", "Sire tag", false)
                .text("dam", "Dam tag", false)
                .text("rfid", "RFID / NFC tag UID", false)
                .choice("status", "Status", STATUS)
                .multiline("notes", "Notes");
        if (a != null) {
            f.set("tag", a.tagNumber).set("species", a.species).set("breed", a.breed).set("sex", a.sex == null ? "" : a.sex)
                    .set("birth", a.birthDate).set("sire", a.sireTag).set("dam", a.damTag).set("rfid", a.rfidTag)
                    .set("status", a.status).set("notes", a.notes);
        } else if (pendingRfid != null) {
            f.set("rfid", pendingRfid);
            pendingRfid = null;
        } else if (pendingTag != null) {
            f.set("tag", pendingTag);
            pendingTag = null;
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, LivestockAnimal existing) {
        LivestockAnimal a = existing == null ? new LivestockAnimal() : existing;
        a.tagNumber = f.str("tag");
        a.species = f.str("species");
        a.breed = f.str("breed");
        String sex = f.str("sex");
        a.sex = sex == null || sex.isEmpty() ? null : sex;
        a.birthDate = f.str("birth");
        a.sireTag = f.str("sire");
        a.damTag = f.str("dam");
        a.rfidTag = f.str("rfid");
        a.status = f.str("status");
        a.notes = f.str("notes");
        return s.livestock.saveAnimal(a);
    }

    @Override
    protected Result<?> delete(LivestockAnimal a) {
        return s.livestock.deleteAnimal(a);
    }
}
