import unittest
from datetime import datetime, timedelta
from weather150 import normalize, ZONE, Weather
import asyncio
class WeatherTests(unittest.TestCase):
 def test_normalized(self):
  now=datetime(2026,12,10,10,tzinfo=ZONE)
  def row(t,temp):return {"time":t.isoformat(),"data":{"instant":{"details":{"air_temperature":temp,"wind_speed":4}},"next_1_hours":{"summary":{"symbol_code":"cloudy"},"details":{}}}}
  result=normalize({"properties":{"timeseries":[row(now,1),row(now+timedelta(hours=1),3)]}},now)
  self.assertEqual(result["current"]["temp"],1)
  self.assertEqual(result["daily"][0]["high"],3)
  self.assertIsNone(result["current"]["precip"])
  self.assertEqual(result["daily"][0]["wind"],4)
  self.assertIsNone(result["daily"][0]["gust"])
  self.assertIsNone(result["daily"][0]["windDirection"])
  self.assertLess(result["current"]["feels"],1)
 def test_wind_direction_and_gust(self):
  now=datetime(2026,12,10,10,tzinfo=ZONE)
  def row(t,s,d,g):return {"time":t.isoformat(),"data":{"instant":{"details":{"air_temperature":1,"wind_speed":s,"wind_from_direction":d,"wind_speed_of_gust":g}}}}
  daily=normalize({"properties":{"timeseries":[row(now,2,350,6),row(now+timedelta(hours=1),6,10,9)]}},now)["daily"][0]
  self.assertEqual(daily["wind"],4)
  self.assertEqual(daily["gust"],9)
  self.assertEqual(daily["windDirection"],0)
 def test_missing(self):
  with self.assertRaises(ValueError):normalize({},datetime.now(ZONE))

class WeatherLatencyTests(unittest.IsolatedAsyncioTestCase):
 async def test_slow_sun_does_not_block_forecast(self):
  weather=Weather()
  now=datetime(2026,12,10,10,tzinfo=ZONE)
  cancelled=asyncio.Event()
  async def sun(session,city,day,lat,lon):
   if day==now.date():return {"sunrise":"today"}
   try:await asyncio.Event().wait()
   finally:cancelled.set()
  weather.sun=sun
  result=await weather.sun_days(None,"test",now,50,30,timeout=.05)
  self.assertEqual(result,[{"sunrise":"today"}])
  self.assertTrue(cancelled.is_set())
