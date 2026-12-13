/**
 * The example plugin "Geräusche": sounds and music for radio plays. The editor finds the plugin as a service of
 * this module.
 */
module at.example.sounds {
    requires fountainizer.plugin.api; // brings fountainizer.api, with the parser's types, along

    provides at.felixb.fountainizer.plugin.Plugin with at.example.sounds.SoundsPlugin;
}
