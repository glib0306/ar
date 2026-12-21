package com.aaris.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/** Farm management modules available in this release. */
public class FarmFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        android.content.Context c = requireContext();
        ScrollView sv = new ScrollView(c);
        LinearLayout root = Ui.column(c, 16);
        sv.addView(root);

        root.addView(Ui.title(c, "Land and crops"));
        root.addView(entry("Farm map", "Fields and observations over an imported offline map (MBTiles, GeoPackage)", MapActivity.class));
        root.addView(entry("Farm in AR (GPS)", "Field edges, crop rows, drone routes and observations over the camera, placed by GPS and compass", GeoArActivity.class));
        root.addView(entry("Fields and maps", "GPS boundaries, area, GeoJSON and GeoPackage import", FieldsActivity.class));
        root.addView(entry("Crop planning", "Spacing, density and plant counts per field", CropPlansActivity.class));
        root.addView(entry("Observations", "Geotagged crop, disease and pest records", ObservationsActivity.class));

        root.addView(Ui.title(c, "Soil and water"));
        root.addView(entry("Soil samples", "Lab results and field readings with interpretation", SoilActivity.class));
        root.addView(entry("Irrigation projects", "Zones, emitters, daily water need and run time", IrrigationActivity.class));
        root.addView(entry("Bluetooth sensors", "Climate sensors that write into the greenhouse, vertical farm, poultry and irrigation logs",
                SensorsActivity.class));

        root.addView(Ui.title(c, "Animals"));
        root.addView(entry("Livestock", "Register, pedigree, health, vaccination and production; QR and NFC/RFID lookup", LivestockActivity.class));

        root.addView(Ui.title(c, "Knowledge base"));
        root.addView(entry("Crop species", "Requirements and growth information", CropsActivity.class));
        root.addView(entry("Diseases and pests", "Symptoms, causes and management references", DiseasesActivity.class));
        return sv;
    }

    private View entry(String title, String subtitle, Class<?> target) {
        View v = LayoutInflater.from(requireContext()).inflate(com.aaris.R.layout.item_two_line, null, false);
        ((android.widget.TextView) v.findViewById(com.aaris.R.id.title)).setText(title);
        ((android.widget.TextView) v.findViewById(com.aaris.R.id.subtitle)).setText(subtitle);
        v.setOnClickListener(x -> startActivity(new Intent(requireContext(), target)));
        return v;
    }
}
