#!/usr/bin/env python3
"""Erzeugt die mitgelieferte Karte app/src/main/assets/karte.json aus OpenStreetMap (ODbL, © OpenStreetMap-Mitwirkende).

  tools/karte.py            holt den Ausschnitt über die Overpass-Schnittstelle
  tools/karte.py roh.json   nimmt eine schon geholte Antwort

Alle Lagen sind ganze Meter um den Bezugspunkt (x nach Osten, y nach Norden); die App rechnet GPS-Lagen genauso um.
"""
import json
import math
import os
import sys
import urllib.parse
import urllib.request

BOX = (50.5270, 6.6300, 50.5490, 6.6680)          # Süd, West, Nord, Ost
LAT0, LON0 = 50.5378, 6.6510                      # Ortsmitte
ABFRAGE = """[out:json][timeout:90][bbox:%f,%f,%f,%f];
(
  way[highway];
  way[building];
  way[landuse~"^(forest|cemetery)$"];
  way[natural~"^(wood|water|scrub)$"];
  way[waterway~"^(stream|river)$"];
  way[amenity~"^(parking|place_of_worship)$"];
  way[leisure~"^(playground|pitch)$"];
  relation[landuse=forest];
  relation[natural~"^(wood|water)$"];
  relation[route~"^(hiking|foot)$"];
  node[amenity~"^(bench|shelter|parking|toilets)$"];
  node[tourism~"^(picnic_site|viewpoint)$"];
  node[leisure~"^(picnic_table|playground)$"];
  node[historic~"^(wayside_cross|wayside_shrine)$"];
  node[highway=bus_stop];
);
out geom;""" % BOX

KX = 111320 * math.cos(math.radians(LAT0))
KY = 110574


def xy(lon, lat):
    return round((lon - LON0) * KX), round((lat - LAT0) * KY)


def linie(geom):
    """Flache Liste x, y, x, y …; aufeinanderfolgende gleiche Punkte fallen weg."""
    aus, letzter = [], None
    for g in geom:
        p = xy(g["lon"], g["lat"])
        if p != letzter:
            aus += p
            letzter = p
    return aus


def innen(flach):
    """Liegt wenigstens ein Punkt im Ausschnitt (mit Rand)?"""
    x0, y0 = xy(BOX[1], BOX[0])
    x1, y1 = xy(BOX[3], BOX[2])
    return any(x0 - 150 <= flach[i] <= x1 + 150 and y0 - 150 <= flach[i + 1] <= y1 + 150 for i in range(0, len(flach), 2))


def ringe(glieder):
    """Wege einer Fläche (Relation) an gemeinsamen Enden zu Ringen fügen."""
    teile = [[(g["lon"], g["lat"]) for g in m["geometry"]] for m in glieder if m.get("geometry")]
    aus = []
    while teile:
        ring = teile.pop()
        weiter = True
        while ring[0] != ring[-1] and weiter:
            weiter = False
            for i, t in enumerate(teile):
                if t[0] == ring[-1]:
                    ring += t[1:]
                elif t[-1] == ring[-1]:
                    ring += t[-2::-1]
                else:
                    continue
                teile.pop(i)
                weiter = True
                break
        if len(ring) > 3:
            aus.append(linie([{"lon": a, "lat": b} for a, b in ring]))
    return aus


STRASSE = {"motorway": 0, "trunk": 0, "primary": 0, "secondary": 0, "tertiary": 0,
           "residential": 1, "unclassified": 1, "living_street": 1, "service": 2,
           "track": 3, "path": 4, "footway": 4, "steps": 4, "pedestrian": 1, "cycleway": 4}
PUNKT = {("amenity", "bench"): "bank", ("amenity", "shelter"): "huette", ("tourism", "picnic_site"): "rast",
         ("leisure", "picnic_table"): "rast", ("amenity", "parking"): "parken", ("amenity", "toilets"): "wc",
         ("tourism", "viewpoint"): "aussicht", ("historic", "wayside_cross"): "kreuz", ("historic", "wayside_shrine"): "kreuz",
         ("leisure", "playground"): "spielplatz", ("highway", "bus_stop"): "bus", ("amenity", "place_of_worship"): "kirche"}


def art(tags):
    for (k, v), a in PUNKT.items():
        if tags.get(k) == v:
            return a
    return None


def mitte(flach):
    n = len(flach) // 2
    return round(sum(flach[0::2]) / n), round(sum(flach[1::2]) / n)


def main():
    if len(sys.argv) > 1:
        roh = json.load(open(sys.argv[1], encoding="utf-8"))
    else:
        anfrage = urllib.request.Request("https://overpass-api.de/api/interpreter", urllib.parse.urlencode({"data": ABFRAGE}).encode(),
                                         {"User-Agent": "weyer-app-karte"})
        roh = json.load(urllib.request.urlopen(anfrage, timeout=120))
    wald, wasser, bach, haus, wege, punkte, routen = [], [], [], [], [], [], []
    for e in roh["elements"]:
        t = e.get("tags", {})
        if e["type"] == "node":
            a = art(t)
            if a:
                x, y = xy(e["lon"], e["lat"])
                p = {"t": a, "x": x, "y": y}
                if t.get("name"):
                    p["n"] = t["name"]
                if a == "bank" and t.get("covered") == "yes":
                    p["t"] = "huette"
                punkte.append(p)
            continue
        if e["type"] == "relation" and t.get("route"):
            # Wanderroute: gezeichnet wird, was im Ausschnitt liegt; die Länge gilt für den ganzen Weg
            stuecke = [m["geometry"] for m in e["members"] if m["type"] == "way" and m.get("geometry")]
            meter = sum(math.hypot((a["lon"] - b["lon"]) * KX, (a["lat"] - b["lat"]) * KY) for g in stuecke for a, b in zip(g, g[1:]))
            try:
                km = float(t.get("distance", "").replace(",", ".").split()[0])
            except (ValueError, IndexError):
                km = meter / 1000
            teile = [f for f in (linie(g) for g in stuecke) if len(f) >= 4 and innen(f)]
            if t.get("name") and teile:
                routen.append({"n": t["name"], "km": round(km, 1), "rund": t.get("roundtrip") == "yes", "p": teile})
            continue
        if e["type"] == "relation":
            aussen = ringe([m for m in e["members"] if m["type"] == "way" and m.get("role") != "inner"])
            loecher = ringe([m for m in e["members"] if m["type"] == "way" and m.get("role") == "inner"])
            if aussen and any(innen(r) for r in aussen):
                (wasser if t.get("natural") == "water" else wald).append(aussen + loecher)
            continue
        flach = linie(e.get("geometry", []))
        if len(flach) < 4 or not innen(flach):
            continue
        if "highway" in t:
            k = STRASSE.get(t["highway"])
            if k is None or t.get("area") == "yes":
                continue
            w = {"k": k, "p": flach}
            if t.get("name") and k < 3:
                w["n"] = t["name"]
            wege.append(w)
        elif "building" in t:
            haus.append(flach)
            if t.get("amenity") == "place_of_worship":
                x, y = mitte(flach)
                punkte.append({"t": "kirche", "x": x, "y": y, **({"n": t["name"]} if t.get("name") else {})})
        elif t.get("waterway"):
            bach.append(flach)
        elif t.get("natural") == "water":
            wasser.append([flach])
        elif t.get("landuse") == "forest" or t.get("natural") in ("wood", "scrub"):
            wald.append([flach])
        elif art(t) in ("parken", "spielplatz"):
            x, y = mitte(flach)
            punkte.append({"t": art(t), "x": x, "y": y, **({"n": t["name"]} if t.get("name") else {})})
    x0, y0 = xy(BOX[1], BOX[0])
    x1, y1 = xy(BOX[3], BOX[2])
    punkte = [p for p in punkte if x0 <= p["x"] <= x1 and y0 <= p["y"] <= y1]
    wege.sort(key=lambda w: -w["k"])
    routen.sort(key=lambda r: r["km"])
    karte = {"lat0": LAT0, "lon0": LON0, "kx": KX, "ky": KY, "box": [x0, y0, x1, y1], "stand": roh.get("osm3s", {}).get("timestamp_osm_base", "")[:10],
             "wald": wald, "wasser": wasser, "bach": bach, "haus": haus, "wege": wege, "punkte": punkte, "routen": routen}
    ziel = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "karte.json")
    with open(ziel, "w", encoding="utf-8") as f:
        json.dump(karte, f, ensure_ascii=False, separators=(",", ":"))
    print(f"{os.path.getsize(ziel) // 1024} KB: {len(wald)} Wald, {len(wasser)} Wasser, {len(bach)} Bach, {len(haus)} Häuser, {len(wege)} Wege, {len(punkte)} Punkte, {len(routen)} Routen")


if __name__ == "__main__":
    main()
