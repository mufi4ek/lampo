import unittest
from datetime import datetime, timedelta
from weather150 import normalize, ZONE
class WeatherTests(unittest.TestCase):
 def test_normalized(self):
  now=datetime(2026,12,10,10,tzinfo=ZONE)
  def row(t,temp):return {"time":t.isoformat(),"data":{"instant":{"details":{"air_temperature":temp,"wind_speed":4}},"next_1_hours":{"summary":{"symbol_code":"cloudy"},"details":{}}}}
  result=normalize({"properties":{"timeseries":[row(now,1),row(now+timedelta(hours=1),3)]}},now)
  self.assertEqual(result["current"]["temp"],1)
  self.assertEqual(result["daily"][0]["high"],3)
  self.assertIsNone(result["current"]["precip"])
  self.assertLess(result["current"]["feels"],1)
 def test_missing(self):
  with self.assertRaises(ValueError):normalize({},datetime.now(ZONE))
