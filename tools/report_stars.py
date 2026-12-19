import ctypes as c
r=c.CDLL('librsvg-2.so.2')
p=c.CDLL('libgdk_pixbuf-2.0.so.0')
r.rsvg_handle_new_from_file.restype=r.rsvg_handle_get_pixbuf.restype=c.c_void_p
for name,colors in [('gold','fffde1 ffe875 ffb329 ff8718 ffda4d 852e12'),('empty','fff6dd e2c9a2 c79970 a66a47 e2c49e 65351f')]:
 a,b,d,e,f,h=colors.split()
 svg=f"""<svg xmlns="http://www.w3.org/2000/svg" width="128" height="128" viewBox="0 0 100 100">
 <defs><linearGradient id="g" x2=".25" y2="1"><stop stop-color="#{a}"/><stop offset=".52" stop-color="#{b}"/><stop offset="1" stop-color="#{d}"/></linearGradient>
 <path id="s" d="M50 8 L63 35 93 39 71 60 77 90 50 75 23 90 29 60 7 39 37 35Z"/></defs>
 <g xmlns:xlink="http://www.w3.org/1999/xlink" stroke-linejoin="round">
 <use xlink:href="#s" stroke="#{h}" stroke-width="12" transform="translate(0 1)"/>
 <use xlink:href="#s" stroke="#{e}" stroke-width="6" fill="url(#g)"/>
 <path d="M50 8L49 51 37 35ZM7 39L49 51 29 60ZM23 90L49 51 50 75ZM77 90L49 51 71 60ZM93 39L49 51 63 35Z" fill="#{f}" opacity=".69"/>
 <path d="M16 40L39 37 50 14 44 42Z" fill="#{a}"/>
 <path d="M35 44L38 51 44 53 38 55 35 62 33 55 26 53 33 51Z" fill="#fff" opacity=".86"/>
 </g></svg>"""
 file=('/tmp/star_'+name+'.svg').encode()
 open(file,'w').write(svg)
 pix=r.rsvg_handle_get_pixbuf(c.c_void_p(r.rsvg_handle_new_from_file(file,None)))
 assert p.gdk_pixbuf_save(c.c_void_p(pix),('src/main/resources/assets/bento/textures/gui/star_'+name+'.png').encode(),b'png',None,None)
