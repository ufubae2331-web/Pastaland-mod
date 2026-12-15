-- Sonidos y música. Los efectos usan sonidos que vienen con Roblox (rbxasset://).
-- Para la música, busca canciones en la Toolbox de Studio (pestaña Audio) y pega aquí su ID.
local SoundService = game:GetService("SoundService")
local TweenService = game:GetService("TweenService")

local EFECTOS: { [string]: { id: string, volumen: number, tono: number } } = {
	clic = { id = "rbxasset://sounds/button.wav", volumen = 0.5, tono = 1.1 },
	moneda = { id = "rbxasset://sounds/electronicpingshort.wav", volumen = 0.35, tono = 1.4 },
	servir = { id = "rbxasset://sounds/electronicpingshort.wav", volumen = 0.6, tono = 1.0 },
	compra = { id = "rbxasset://sounds/clickfast.wav", volumen = 0.7, tono = 1.0 },
	choque = { id = "rbxasset://sounds/collide.wav", volumen = 0.8, tono = 0.8 },
	turbo = { id = "rbxasset://sounds/swordlunge.wav", volumen = 0.6, tono = 0.8 },
	amasar = { id = "rbxasset://sounds/snap.wav", volumen = 0.3, tono = 1.3 },
	evento = { id = "rbxasset://sounds/electronicpingshort.wav", volumen = 0.7, tono = 0.7 },
	logro = { id = "rbxasset://sounds/victory.wav", volumen = 0.6, tono = 1.0 },
	enfadado = { id = "rbxasset://sounds/uuhhh.mp3", volumen = 0.4, tono = 1.3 },
}

-- Pega aquí IDs de música (por ejemplo "rbxassetid://1234567890"). Vacío = sin música.
local MUSICA: { [string]: string } = {
	lobby = "",
	viaje = "",
	servicio = "",
}

local Sonidos = {}

-- Grupos para controlar el volumen desde los ajustes
local grupoEfectos = Instance.new("SoundGroup")
grupoEfectos.Name = "Efectos"
grupoEfectos.Volume = 0.8
grupoEfectos.Parent = SoundService
local grupoMusica = Instance.new("SoundGroup")
grupoMusica.Name = "Musica"
grupoMusica.Volume = 0.6
grupoMusica.Parent = SoundService

function Sonidos.volumen(musica: number, efectos: number)
	grupoMusica.Volume = musica
	grupoEfectos.Volume = efectos
end

local plantillas: { [string]: Sound } = {}
for nombre, datos in EFECTOS do
	local s = Instance.new("Sound")
	s.Name = nombre
	s.SoundId = datos.id
	s.Volume = datos.volumen
	s.PlaybackSpeed = datos.tono
	s.SoundGroup = grupoEfectos
	s.Parent = SoundService
	plantillas[nombre] = s
end

function Sonidos.tocar(nombre: string, variacion: boolean?)
	local s = plantillas[nombre]
	if not s then
		return
	end
	if variacion then
		s.PlaybackSpeed = EFECTOS[nombre].tono * (0.9 + math.random() * 0.25)
	end
	SoundService:PlayLocalSound(s)
end

local musica = Instance.new("Sound")
musica.Name = "Musica"
musica.Looped = true
musica.Volume = 0
musica.SoundGroup = grupoMusica
musica.Parent = SoundService
local pistaActual = ""

function Sonidos.musica(pista: string)
	local id = MUSICA[pista] or ""
	if id == pistaActual then
		return
	end
	pistaActual = id
	TweenService:Create(musica, TweenInfo.new(0.6), { Volume = 0 }):Play()
	task.delay(0.6, function()
		if pistaActual ~= id then
			return
		end
		musica:Stop()
		if id ~= "" then
			musica.SoundId = id
			musica:Play()
			TweenService:Create(musica, TweenInfo.new(1), { Volume = 0.5 }):Play()
		end
	end)
end

return Sonidos
