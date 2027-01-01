"""Sumy regression cases, using synthetic metadata and image geometry."""
import io
import json
import unittest
from copy import deepcopy
from datetime import datetime,timedelta
from unittest.mock import AsyncMock,patch
from PIL import Image,ImageDraw
from regional11 import GROUPS,NEWS,IMAGE,KEY,publications,decode_rows,segments,fetch
from normalize import KYIV
from data_engine import SourceRejected,approved_read,day_key
from source_registry import get

NOW=datetime(2027,1,1,17,0,tzinfo=KYIV)
DAY=NOW.date()
URL="https://www.soe.com.ua/uploads/public/news/"+"a"*32+".png"

def post(ident=10,stamp=NOW-timedelta(hours=1),title="Зміни в застосуванні ГПВ на Сумщині",url=URL):
    return {"id":ident,"categories":[{"id":1,"name":"ГПВ"}],"title":title,
            "createdAt":stamp.isoformat(),"updatedAt":NOW.isoformat(),"date":DAY.isoformat(),
            "content":{"content":f'<p>ГПВ на 01-01-2027.</p><img src="{url}">'}}

def page(rows,extra=""):
    flight=extra+'12:["$","$x",null,{"newsItems":'+json.dumps({"data":rows},ensure_ascii=False)+'}]'
    return "<script>self.__next_f.push("+json.dumps([1,flight],ensure_ascii=False)+")</script>"

def words():
    out={"date":[("01.01.2027",99)]}
    for i,g in enumerate(GROUPS):
        out[f"g{i}"]=[(g,99)]
        out[f"t{i}.0"]=[("00:00",99),("-",99),("02:00",99)]
        out[f"d{i}.0"]=[("2",99),("год.",60),("00",99),("хв.",60)]
    return out

def image(width=1324,empty=False,gap=False):
    im=Image.new("RGB",(width,1862),(10,30,90));d=ImageDraw.Draw(im)
    for i in range(12):
        y=round(236+i*130.28)
        if empty and i==4:continue
        d.rectangle((202,y,440,y+107),fill=(241,241,241))
        if gap and i==4:d.rectangle((746,y,984,y+107),fill=(255,249,205))
    f=io.BytesIO();im.save(f,format="PNG");return f.getvalue()

class SumyNewsTests(unittest.TestCase):
    def test_latest_creation_not_views_or_pin_order(self):
        a=post(7,NOW-timedelta(hours=2));b=post(8,NOW-timedelta(hours=1))
        a["updatedAt"]=(NOW+timedelta(minutes=1)).isoformat()
        result=publications(page([b,a]),NOW)
        self.assertEqual(result[DAY][:2],(NOW-timedelta(hours=1),8))
    def test_flight_utf8_length_reference(self):
        a=post(title="Графіки погодинних відключень на 01-01-2027")
        body=a["content"]["content"];a["content"]["content"]="$41"
        frame=f"41:T{len(body.encode()):x},{body}"
        self.assertEqual(publications(page([a],frame),NOW)[DAY][2],URL)
    def test_bad_latest_does_not_fall_back_to_older(self):
        a=post(1,NOW-timedelta(hours=2));b=post(2,url="https://other.example/image.png")
        with self.assertRaisesRegex(SourceRejected,"invalid_sumy_article"):publications(page([a,b]),NOW)
    def test_unknown_new_gpv_post_blocks_old(self):
        a=post(1,NOW-timedelta(hours=2));b=post(2,title="Графіки тимчасово скасовано")
        with self.assertRaisesRegex(SourceRejected,"invalid_sumy_article"):publications(page([a,b]),NOW)
    def test_date_content_and_publish_time_required(self):
        a=post();a["content"]["content"]=a["content"]["content"].replace("01-01-2027","31-12-2026")
        with self.assertRaises(SourceRejected):publications(page([a]),NOW)
        a=post(stamp=NOW-timedelta(hours=25))
        with self.assertRaises(SourceRejected):publications(page([a]),NOW)
    def test_registry_and_exact_image_path(self):
        self.assertIsNotNone(get("sumy-oe",KEY,NEWS))
        for url in (URL+"?x=1",URL.replace("https","http"),URL.replace("www.soe.com.ua","www.soe.com.ua.evil.example"),URL.replace(".png",".jpg")):
            self.assertIsNone(IMAGE.fullmatch(url))

class SumyImageTests(unittest.TestCase):
    def test_known_layouts(self):
        for width in (1324,1596):
            self.assertEqual(len(segments(image(width))),37)
    def test_empty_row_gap_or_new_dimensions_rejected(self):
        for raw in (image(empty=True),image(gap=True),image(1400),b"not an image"):
            with self.subTest(raw=raw[:24]),self.assertRaises(SourceRejected):segments(raw)
    def test_all_groups_and_midnight(self):
        w=words();w["t0.0"]=[("22:00",99),("-",99),("00:00",99)]
        d=decode_rows(w,DAY,GROUPS)
        self.assertEqual(len(d),12);self.assertEqual(d["GPV1.1"]["24"],"s22")
        self.assertEqual(d["GPV1.1"]["1"],"s11")
    def test_low_confidence_wrong_day_wrong_group(self):
        for key,data in (("t0.0",[("00:00",55),("-",99),("02:00",99)]),
                         ("date",[("31.12.2026",99)]),("g0",[("1.2",99)])):
            w=words();w[key]=data
            with self.assertRaises(SourceRejected):decode_rows(w,DAY,GROUPS)
    def test_wrong_duration_or_overlap_rejected(self):
        w=words();w["d0.0"]=[("3",99),("год.",60),("00",99)]
        with self.assertRaisesRegex(SourceRejected,"image_duration_mismatch"):decode_rows(w,DAY,GROUPS)
        w=words();w["t0.1"]=[("01:00",99),("-",99),("03:00",99)];w["d0.1"]=w["d0.0"]
        with self.assertRaisesRegex(SourceRejected,"invalid_interval"):decode_rows(w,DAY,GROUPS)
    def test_zero_duration_hour_normalization(self):
        w=words();w["t0.0"]=[("00:00",99),("-",99),("00:30",99)]
        w["d0.0"]=[("O",55),("год.",30),("30",99),("хв.",40)]
        self.assertEqual(decode_rows(w,DAY,GROUPS)["GPV1.1"]["1"],"s21")

class SumyFetchTests(unittest.IsolatedAsyncioTestCase):
    async def test_exact_path_and_fetch(self):
        plan=decode_rows(words(),DAY,GROUPS)
        with patch("data_engine.approved_read",new=AsyncMock(side_effect=[page([post()]),b"raw"])) as read,patch("regional11.decode_image",return_value=plan):
            result=await fetch(None,GROUPS,NOW)
        self.assertEqual(result["fact"]["data"][day_key(DAY)],plan)
        self.assertEqual(result["dayPublications"][day_key(DAY)]["postId"],10)
        self.assertEqual(read.await_args_list[1].kwargs,{"binary":True})
    async def test_no_arbitrary_binary_fetch(self):
        with self.assertRaisesRegex(SourceRejected,"unknown_source"):
            await approved_read(None,"https://example.com/test.png",binary=True)
